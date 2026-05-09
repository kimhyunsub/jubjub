package com.jupjup.item.dto;

/**
 * 감정평가 이력 1행.
 *
 * @param appraiserOrg     감정평가기관명 — apslEvlOrgNm
 * @param appraiser        감정평가사 — apslApprNm
 * @param evaluatedYmd     평가일자 (yyyyMMdd 문자열, 원본 유지) — apslEvlYmd
 * @param appraisedAmount  감정평가액 (원) — apslEvlAmt
 * @param documentUrl      감정평가서 URL — urlAdr
 */
public record AppraisalItemResponse(
        String appraiserOrg,
        String appraiser,
        String evaluatedYmd,
        Long appraisedAmount,
        String documentUrl
) {
}
