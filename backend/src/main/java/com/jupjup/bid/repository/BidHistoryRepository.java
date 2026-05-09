package com.jupjup.bid.repository;

import com.jupjup.bid.domain.BidHistory;
import com.jupjup.bid.dto.BidRateStatsRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * BidHistory JPA 레포지토리.
 *
 * <p>차세대 자연 키: {@code (thngNo, pbctNo, bidRound)} —
 * upsert 시 이 키로 기존 row 를 조회한다.</p>
 */
public interface BidHistoryRepository extends JpaRepository<BidHistory, Long> {

    /** 자연 키로 단건 조회 — upsert 진입점. */
    Optional<BidHistory> findByThngNoAndPbctNoAndBidRound(String thngNo, Long pbctNo, Integer bidRound);

    /** 특정 물건의 모든 입찰이력 (개찰 시간 역순). */
    List<BidHistory> findByThngNoOrderByBidDateDesc(String thngNo);

    /**
     * 여러 thngNo 의 "가장 최신 회차" 의 lowstBidRatio 를 한 번에 조회.
     *
     * <p>목록 화면에서 Item.minBidPrice 가 비어 있는(=회차 미생성) 케이스에
     * bid_history 의 마지막 회차 비율을 fallback 으로 노출하기 위함.</p>
     *
     * <p>각 thngNo 에 대해 bidRound DESC 로 1건만 — Postgres window function 으로 N+1 회피.</p>
     *
     * @return [thngNo, lowstBidRatio] 페어 — Object[2]
     */
    @Query(value = """
            SELECT thng_no, lowst_bid_ratio FROM (
              SELECT thng_no, lowst_bid_ratio,
                     ROW_NUMBER() OVER (PARTITION BY thng_no ORDER BY bid_round DESC) AS rn
              FROM bid_history
              WHERE thng_no IN (:thngNos)
                AND lowst_bid_ratio IS NOT NULL
                AND lowst_bid_ratio > 0
            ) t WHERE rn = 1
            """, nativeQuery = true)
    List<Object[]> findLatestRatioByThngNoIn(@Param("thngNos") Collection<String> thngNos);

    /**
     * 여러 thngNo 의 "유찰 회차 수" 를 한 번에 집계.
     *
     * <p>차세대 list 응답의 {@code bidPrgnNft} 가 항상 1로 와서 item.fail_count 가
     * 99.9% 0 으로 적재되는 문제를 보완하기 위함. bid_history 에서 bid_result LIKE '%유찰%'
     * row 를 thng_no 별로 카운트.</p>
     *
     * @return [thngNo, count] 페어 — count 는 Long
     */
    @Query(value = """
            SELECT thng_no, COUNT(*)
            FROM bid_history
            WHERE thng_no IN (:thngNos)
              AND bid_result LIKE '%유찰%'
            GROUP BY thng_no
            """, nativeQuery = true)
    List<Object[]> countFailedRoundsByThngNoIn(@Param("thngNos") Collection<String> thngNos);

    // ----------------------------------------------------------------
    // 낙찰가율 통계 — `/api/v1/stats/bid-rate`
    // ----------------------------------------------------------------

    /**
     * 시도 단위 낙찰가율 집계.
     * <ul>
     *   <li>대상: {@code bid_result = '낙찰'} 인 row</li>
     *   <li>기간: {@code bid_date >= since}</li>
     *   <li>가격: item 감정가 범위 ({@code minPrice}/{@code maxPrice} 가 null 이면 무시)</li>
     * </ul>
     *
     * <p>{@code count desc} 정렬로 빈도 높은 지역이 먼저 오도록 한다.</p>
     */
    @Query("""
            SELECT new com.jupjup.bid.dto.BidRateStatsRow(
                       i.sido,
                       COUNT(h),
                       AVG(h.bidRate),
                       AVG(h.winningPrice))
            FROM BidHistory h
            JOIN com.jupjup.item.domain.Item i ON i.thngNo = h.thngNo
            WHERE h.bidResult LIKE '%낙찰%'
              AND h.bidRate IS NOT NULL
              AND h.bidDate >= :since
              AND (:minPrice IS NULL OR i.appraisalPrice >= :minPrice)
              AND (:maxPrice IS NULL OR i.appraisalPrice <= :maxPrice)
              AND i.sido IS NOT NULL
            GROUP BY i.sido
            ORDER BY COUNT(h) DESC, i.sido ASC
            """)
    List<BidRateStatsRow> aggregateBidRateBySido(
            @Param("since")    Instant since,
            @Param("minPrice") Long minPrice,
            @Param("maxPrice") Long maxPrice);

    /**
     * 특정 시도 내 시군구 단위 낙찰가율 집계.
     * 파라미터 의미는 {@link #aggregateBidRateBySido} 와 동일.
     */
    @Query("""
            SELECT new com.jupjup.bid.dto.BidRateStatsRow(
                       i.sigungu,
                       COUNT(h),
                       AVG(h.bidRate),
                       AVG(h.winningPrice))
            FROM BidHistory h
            JOIN com.jupjup.item.domain.Item i ON i.thngNo = h.thngNo
            WHERE h.bidResult LIKE '%낙찰%'
              AND h.bidRate IS NOT NULL
              AND h.bidDate >= :since
              AND (:minPrice IS NULL OR i.appraisalPrice >= :minPrice)
              AND (:maxPrice IS NULL OR i.appraisalPrice <= :maxPrice)
              AND i.sido = :sido
              AND i.sigungu IS NOT NULL
            GROUP BY i.sigungu
            ORDER BY COUNT(h) DESC, i.sigungu ASC
            """)
    List<BidRateStatsRow> aggregateBidRateBySigungu(
            @Param("sido")     String sido,
            @Param("since")    Instant since,
            @Param("minPrice") Long minPrice,
            @Param("maxPrice") Long maxPrice);
}
