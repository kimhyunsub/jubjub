package com.jupjup.item.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 공매 물건 상세 응답 DTO.
 * gdsDetail, detailCollectedAt, photos 는 detailCollected=false 인 경우 null/빈 리스트.
 */
public record ItemDetailResponse(
        String thngNo,
        String plnmNo,
        String itemName,
        String itemAddress,
        String sido,
        String sigungu,
        String eupMyunDong,
        Long appraisalPrice,
        Long minBidPrice,
        BigDecimal reductionRate,
        Integer failCount,
        Instant bidStartDt,
        Instant bidEndDt,
        String status,
        String gdsDetail,
        List<String> photos,
        Instant detailCollectedAt,
        boolean dataComplete,
        // ── 온비드 부동산 상세 deep link 식별자 (frontend 가 URL 합성에 사용) ──
        Long   onbidCltrno,
        Long   pbctNo,
        Long   pbctCdtnNo,
        String prptDivCd
) {
}
