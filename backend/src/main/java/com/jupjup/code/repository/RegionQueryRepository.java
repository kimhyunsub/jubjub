package com.jupjup.code.repository;

import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.domain.QItem;
import com.querydsl.core.Tuple;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 지역 코드 조회 레포지토리.
 * item 테이블에서 ACTIVE/FAILED 상태의 DISTINCT sido/sigungu 를 조회한다.
 */
@Repository
@RequiredArgsConstructor
public class RegionQueryRepository {

    private final JPAQueryFactory queryFactory;
    private static final QItem item = QItem.item;

    private static final List<ItemStatus> VISIBLE_STATUSES =
            List.of(ItemStatus.ACTIVE, ItemStatus.FAILED);

    /**
     * ACTIVE/FAILED 물건에서 사용 중인 DISTINCT (sido, sigungu) 조합을 조회한다.
     * sido, sigungu ASC 정렬 적용. sigungu 가 null 인 sido(예: 세종특별자치시)도 포함해
     * dropdown 에서 누락되지 않게 한다.
     *
     * @return (sido, sigungu) 튜플 목록 — sido 가 null 인 행은 제외, sigungu 는 null 가능
     */
    public List<Tuple> findDistinctSidoSigungu() {
        return queryFactory
                .select(item.sido, item.sigungu)
                .from(item)
                .where(
                        item.status.in(VISIBLE_STATUSES),
                        item.sido.isNotNull()
                )
                .distinct()
                .orderBy(item.sido.asc(), item.sigungu.asc().nullsLast())
                .fetch();
    }
}
