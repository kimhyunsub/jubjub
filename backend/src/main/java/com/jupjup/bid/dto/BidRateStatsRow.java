package com.jupjup.bid.dto;

/**
 * 낙찰가율 통계 단일 row.
 * 시도 또는 시군구 단위 집계 결과 — {@code region} 의 의미는 {@link BidRateStatsResponse#groupBy()} 참조.
 *
 * <p>Hibernate 6 의 {@code AVG()} 는 {@link Double} 을 반환한다. 표현 레이어에서
 * 필요 시 반올림/포맷팅을 적용한다.</p>
 *
 * @param region          지역명 (시도 또는 시군구)
 * @param count           낙찰 건수
 * @param avgBidRate      감정가 대비 낙찰가율 평균 (%) — bid_history.bid_rate 평균
 * @param avgWinningPrice 평균 낙찰가 (원)
 */
public record BidRateStatsRow(
        String region,
        long count,
        Double avgBidRate,
        Double avgWinningPrice
) {
}
