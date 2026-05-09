package com.jupjup.item.dto;

import java.util.List;

/**
 * {@code GET /api/v1/items/{thngNo}/appraisal} 응답.
 * detail 미수집 상태에서는 items 빈 리스트 + {@code dataComplete=false}.
 */
public record AppraisalResponse(
        String thngNo,
        int totalCount,
        boolean dataComplete,
        List<AppraisalItemResponse> items
) {
}
