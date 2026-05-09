package com.jupjup.item.dto;

/**
 * 임차/임대 1행.
 *
 * @param rightType        권리구분 — irstDivNm (예: 임차인, 전세권자)
 * @param tenantName       임차인명 — cltrInprNm
 * @param depositAmount    보증금 (원) — bidGrteeAmt
 * @param monthlyRent      월세 (원) — mthrAmt
 * @param convertedDeposit 환산보증금 (원, 보증금+월세×100) — convGrteeAmt
 * @param confirmedYmd     확정일자 (yyyyMMdd 문자열, 원본 유지) — cfmtnYmd
 * @param movedInYmd       전입일자 (yyyyMMdd 문자열, 원본 유지) — mvinYmd
 */
public record TenantItemResponse(
        String rightType,
        String tenantName,
        Long depositAmount,
        Long monthlyRent,
        Long convertedDeposit,
        String confirmedYmd,
        String movedInYmd
) {
}
