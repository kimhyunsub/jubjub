package com.jupjup.bid.dto;

/**
 * 낙찰가율 통계 집계 기간 옵션.
 *
 * <p>사용자 요청 파라미터로 받아 {@code bid_history.bid_date} 의
 * 하한 컷오프(now - days)를 결정한다.</p>
 */
public enum BidRateStatsPeriod {

    DAYS_30(30),
    DAYS_90(90),
    YEAR_1(365);

    private final int days;

    BidRateStatsPeriod(int days) {
        this.days = days;
    }

    public int days() {
        return days;
    }
}
