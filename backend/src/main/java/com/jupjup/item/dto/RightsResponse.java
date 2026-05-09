package com.jupjup.item.dto;

import java.util.List;

/**
 * {@code GET /api/v1/items/{thngNo}/rights} 응답.
 *
 * <p>{@code dataComplete=false} 인 경우는 detail 미수집 상태 — items 는 빈 리스트.
 * 클라이언트는 추후 다시 조회하면 상세 수집 후의 권리 정보를 받을 수 있다.</p>
 */
public record RightsResponse(
        String thngNo,
        int totalCount,
        boolean dataComplete,
        List<RightsItemResponse> items
) {
}
