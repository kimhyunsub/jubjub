package com.jupjup.item.domain;

/**
 * 목록 정렬 옵션.
 * 허용된 6가지 값 외에는 400 을 반환한다.
 */
public enum SortOption {
    BID_END_ASC,
    PRICE_ASC,
    PRICE_DESC,
    REDUCTION_DESC,
    FAIL_COUNT_DESC,
    CREATED_DESC
}
