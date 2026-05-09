package com.jupjup.admin.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 수동 수집 트리거 요청 DTO.
 */
public record CollectTriggerRequest(

        /**
         * 수집 대상 선택.
         * <ul>
         *   <li>LIST        — 목록 수집만</li>
         *   <li>DETAIL      — 상세 수집만</li>
         *   <li>BID_HISTORY — 입찰결과 수집만</li>
         *   <li>EXPIRE      — 마감된 ACTIVE → EXPIRED 전이 (외부 API 미사용)</li>
         *   <li>BOTH        — 목록 + 상세 순차 실행</li>
         * </ul>
         */
        @NotNull(message = "target 은 필수입니다 (LIST | DETAIL | BID_HISTORY | EXPIRE | BOTH)")
        CollectTarget target
) {
    public enum CollectTarget {
        LIST, DETAIL, BID_HISTORY, EXPIRE, BOTH
    }
}
