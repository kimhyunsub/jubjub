package com.jupjup.item.dto;

import java.util.List;

/**
 * {@code GET /api/v1/items/{thngNo}/tenants} 응답.
 * detail 미수집 상태에서는 items 빈 리스트 + {@code dataComplete=false}.
 */
public record TenantsResponse(
        String thngNo,
        int totalCount,
        boolean dataComplete,
        List<TenantItemResponse> items
) {
}
