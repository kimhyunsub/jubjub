package com.jupjup.item.dto;

import java.util.List;

/**
 * {@code GET /api/v1/items/{thngNo}/schedule} 응답.
 * 회차 ASC 정렬. {@code totalRounds} 는 응답에 포함된 회차 수.
 */
public record ScheduleResponse(
        String thngNo,
        int totalRounds,
        List<ScheduleEntryResponse> rounds
) {
}
