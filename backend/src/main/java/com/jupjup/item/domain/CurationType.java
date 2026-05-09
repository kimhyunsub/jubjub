package com.jupjup.item.domain;

/**
 * 큐레이션 목록 유형.
 *
 * <p>각 유형은 고정된 추가 조건/정렬을 가진다. 사용자 sort 파라미터는 무시되고,
 * 시도/시군구/가격/페이지 필터만 일반 검색과 동일하게 적용된다.</p>
 *
 * <ul>
 *   <li>{@link #NEW}          — 최근 등록 (createdAt &gt;= now - 7d), CREATED_DESC</li>
 *   <li>{@link #CLOSING_SOON} — 마감임박 (now ≤ bidEndDt &lt; now + 7d), BID_END_ASC</li>
 *   <li>{@link #HALF_PRICE}   — 50% 체감 (reductionRate ≤ 50), reductionRate ASC (체감 큰 순)</li>
 * </ul>
 */
public enum CurationType {
    NEW,
    CLOSING_SOON,
    HALF_PRICE
}
