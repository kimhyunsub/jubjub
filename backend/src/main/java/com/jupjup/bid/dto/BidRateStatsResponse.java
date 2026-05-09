package com.jupjup.bid.dto;

import java.util.List;

/**
 * 낙찰가율 통계 응답.
 *
 * @param groupBy 집계 단위 — {@code "sido"} (시도) 또는 {@code "sigungu"} (시군구)
 * @param period  요청한 집계 기간
 * @param rows    지역별 통계 row 목록 (count desc 정렬)
 */
public record BidRateStatsResponse(
        String groupBy,
        BidRateStatsPeriod period,
        List<BidRateStatsRow> rows
) {
}
