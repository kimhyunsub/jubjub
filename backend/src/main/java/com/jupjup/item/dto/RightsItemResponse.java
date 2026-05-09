package com.jupjup.item.dto;

/**
 * 등기 권리 1행.
 *
 * @param rightType    권리종류 (근저당권/가압류 등) — irstDivNm
 * @param rightHolder  권리자명 — cltrInprNm
 * @param settledAmount 설정금액 (원) — inprStngAmt
 * @param registeredYmd 등기일자 (yyyyMMdd 문자열, 원본 그대로 유지) — rgstYmd
 */
public record RightsItemResponse(
        String rightType,
        String rightHolder,
        Long settledAmount,
        String registeredYmd
) {
}
