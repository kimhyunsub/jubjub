package com.jupjup.item.dto;

import com.jupjup.common.response.PageMeta;

import java.util.List;

/**
 * 공매 목록 API 응답 — items 배열 + 페이지 메타.
 */
public record ItemListResponse(
        List<ItemSummaryResponse> items,
        PageMeta page
) {
}
