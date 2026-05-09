package com.jupjup.bid.dto;

import java.util.List;

/**
 * {@code GET /api/v1/items/{thngNo}/bid-history} 응답.
 *
 * <p>회차 역순(개찰일시 DESC)으로 정렬된 입찰이력. {@code totalCount} 는 페이지네이션 없이
 * 단순 행 수.</p>
 */
public record BidHistoryListResponse(
        String thngNo,
        int totalCount,
        List<BidHistoryItemResponse> items
) {
}
