package com.jupjup.bid.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 입찰이력 단일 회차 응답.
 *
 * @param bidRound       회차
 * @param bidDate        개찰일시
 * @param bidResult      결과 상태명 (낙찰/유찰/취소 등)
 * @param bidCount       유효 입찰자 수
 * @param invalidBidCount 무효 입찰자 수
 * @param appraisalPrice  당시 감정가 (원)
 * @param winningPrice    낙찰가 (원, 유찰이면 null)
 * @param bidRate         감정가 대비 낙찰가율 (%)
 * @param lowstBidRatio   감정가 대비 최저입찰가율 (%) — 회차 진입 시점의 체감률
 */
public record BidHistoryItemResponse(
        Integer bidRound,
        Instant bidDate,
        String bidResult,
        Integer bidCount,
        Integer invalidBidCount,
        Long appraisalPrice,
        Long winningPrice,
        BigDecimal bidRate,
        BigDecimal lowstBidRatio
) {
}
