package com.jupjup.admin.dto;

/**
 * 수동 수집 트리거 응답 DTO.
 */
public record CollectTriggerResponse(
        int collected,
        int failed,
        int quotaLeft
) {
    public static CollectTriggerResponse of(int collected, int failed, int quotaLeft) {
        return new CollectTriggerResponse(collected, failed, quotaLeft);
    }
}
