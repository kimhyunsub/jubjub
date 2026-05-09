package com.jupjup.item.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 공매 목록 단일 물건 응답 DTO.
 * thumbnailUrl 은 MVP 범위에서 null 허용.
 */
public record ItemSummaryResponse(
        String thngNo,
        String itemName,
        String sido,
        String sigungu,
        String eupMyunDong,
        String itemAddress,
        Long appraisalPrice,
        Long minBidPrice,
        BigDecimal reductionRate,
        Integer failCount,
        Instant bidStartDt,
        Instant bidEndDt,
        String status,
        String thumbnailUrl
) {
}
