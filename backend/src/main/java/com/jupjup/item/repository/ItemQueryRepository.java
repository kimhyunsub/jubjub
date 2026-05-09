package com.jupjup.item.repository;

import com.jupjup.item.domain.CurationType;
import com.jupjup.item.domain.Item;
import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.domain.QItem;
import com.jupjup.item.domain.SortOption;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 공매 물건 동적 쿼리 레포지토리.
 *
 * <p>N+1 없음: 단일 selectFrom 으로 모든 필드를 가져온다.
 * 연관 엔티티가 없으므로 fetch join 불필요.</p>
 */
@Repository
@RequiredArgsConstructor
public class ItemQueryRepository {

    private final JPAQueryFactory queryFactory;
    private static final QItem item = QItem.item;

    private static final List<ItemStatus> VISIBLE_STATUSES =
            List.of(ItemStatus.ACTIVE, ItemStatus.FAILED);

    private static final int          NEW_RECENT_DAYS       = 7;
    private static final int          CLOSING_SOON_DAYS     = 7;
    private static final BigDecimal   HALF_PRICE_THRESHOLD  = BigDecimal.valueOf(50);

    /**
     * 검색 조건에 맞는 물건 목록을 페이지네이션하여 조회한다.
     *
     * @param sido      시도 필터 (null = 전체)
     * @param sigungu   시군구 필터 (null = 전체)
     * @param minPrice  감정가 최소 (0 = 하한 없음)
     * @param maxPrice  감정가 최대
     * @param failCount 유찰 횟수 이상 (null = 전체)
     * @param sort      정렬 기준 (curation 이 지정되면 무시)
     * @param curation  큐레이션 유형 (null = 일반 검색)
     * @param offset    페이지 오프셋 ((page-1) * size)
     * @param limit     페이지 크기
     * @return 물건 목록
     */
    public List<Item> findItems(
            String sido,
            String sigungu,
            Long minPrice,
            Long maxPrice,
            Integer failCount,
            ItemStatus status,
            SortOption sort,
            CurationType curation,
            long offset,
            int limit
    ) {
        return queryFactory
                .selectFrom(item)
                .where(buildPredicate(sido, sigungu, minPrice, maxPrice, failCount, status, curation))
                .orderBy(curation != null ? curationOrder(curation) : primaryOrder(sort), item.id.asc())
                .offset(offset)
                .limit(limit)
                .fetch();
    }

    /**
     * 검색 조건에 맞는 전체 건수를 조회한다 (count 쿼리 분리).
     */
    public long countItems(
            String sido,
            String sigungu,
            Long minPrice,
            Long maxPrice,
            Integer failCount,
            ItemStatus status,
            CurationType curation
    ) {
        Long count = queryFactory
                .select(item.count())
                .from(item)
                .where(buildPredicate(sido, sigungu, minPrice, maxPrice, failCount, status, curation))
                .fetchOne();
        return count != null ? count : 0L;
    }

    // ----------------------------------------------------------------
    // Private helpers
    // ----------------------------------------------------------------

    private BooleanBuilder buildPredicate(
            String sido,
            String sigungu,
            Long minPrice,
            Long maxPrice,
            Integer failCount,
            ItemStatus status,
            CurationType curation
    ) {
        BooleanBuilder where = new BooleanBuilder();

        // 노출 가능 상태: status 파라미터가 주어지면 그 단일 값만(VISIBLE_STATUSES 안에 한해), 아니면 ACTIVE+FAILED.
        if (status != null && VISIBLE_STATUSES.contains(status)) {
            where.and(item.status.eq(status));
        } else {
            where.and(item.status.in(VISIBLE_STATUSES));
        }

        // 마감 시각 필터는 ACTIVE 에만 적용.
        // FAILED 매물은 다음 회차로 자동 이어지지만 item.bid_end_dt 가 갱신되지 않아
        // 시간 필터를 함께 적용하면 화면에서 거의 사라진다 (실측: FAILED 500건 중 492건이 과거).
        where.and(item.status.ne(ItemStatus.ACTIVE).or(item.bidEndDt.gt(Instant.now())));

        if (sido != null) {
            where.and(item.sido.eq(sido));
        }
        if (sigungu != null) {
            where.and(item.sigungu.eq(sigungu));
        }
        // minPrice == 0 이면 하한 조건 생략
        if (minPrice != null && minPrice != 0L) {
            where.and(item.appraisalPrice.goe(minPrice));
        }
        if (maxPrice != null) {
            where.and(item.appraisalPrice.loe(maxPrice));
        }
        if (failCount != null) {
            // failCount=0 ("없음") 은 정확 매치, 1+ 는 이상.
            if (failCount == 0) {
                where.and(item.failCount.eq(0));
            } else {
                where.and(item.failCount.goe(failCount));
            }
        }

        applyCurationPredicate(where, curation);

        return where;
    }

    /**
     * 큐레이션별 추가 조건. {@code curation} 이 null 이면 no-op.
     * 컷오프 기준점은 호출 시점의 {@link Instant#now()} — 페이지네이션 일관성을 위해 단일 시점에 평가한다.
     */
    private void applyCurationPredicate(BooleanBuilder where, CurationType curation) {
        if (curation == null) return;
        Instant now = Instant.now();
        switch (curation) {
            case NEW -> where.and(item.createdAt.goe(now.minus(NEW_RECENT_DAYS, ChronoUnit.DAYS)));
            case CLOSING_SOON -> {
                where.and(item.bidEndDt.goe(now));
                where.and(item.bidEndDt.lt(now.plus(CLOSING_SOON_DAYS, ChronoUnit.DAYS)));
            }
            case HALF_PRICE -> where.and(item.reductionRate.loe(HALF_PRICE_THRESHOLD));
        }
    }

    private OrderSpecifier<?> primaryOrder(SortOption sort) {
        // PostgreSQL 기본은 ASC NULLS LAST / DESC NULLS FIRST. 차세대 응답에서
        // reductionRate/minBidPrice 가 99.8% NULL 이라 DESC 정렬 시 NULL 1482건이
        // 앞 페이지를 점유 → 의미있는 3건이 묻힘. 모든 nullable 필드에 NULLS LAST 명시.
        return switch (sort) {
            case BID_END_ASC     -> item.bidEndDt.asc().nullsLast();
            case PRICE_ASC       -> item.appraisalPrice.asc().nullsLast();
            case PRICE_DESC      -> item.appraisalPrice.desc().nullsLast();
            case REDUCTION_DESC  -> item.reductionRate.desc().nullsLast();
            case FAIL_COUNT_DESC -> item.failCount.desc();
            case CREATED_DESC    -> item.createdAt.desc();
        };
    }

    /**
     * 큐레이션 정렬:
     * <ul>
     *   <li>{@code NEW}          → createdAt DESC (최근 등록 먼저)</li>
     *   <li>{@code CLOSING_SOON} → bidEndDt   ASC (마감 임박 먼저)</li>
     *   <li>{@code HALF_PRICE}   → reductionRate ASC (체감률이 작을수록 가격이 많이 떨어진 매물)</li>
     * </ul>
     */
    private OrderSpecifier<?> curationOrder(CurationType curation) {
        return switch (curation) {
            case NEW          -> item.createdAt.desc();
            case CLOSING_SOON -> item.bidEndDt.asc().nullsLast();
            case HALF_PRICE   -> item.reductionRate.asc().nullsLast();
        };
    }
}
