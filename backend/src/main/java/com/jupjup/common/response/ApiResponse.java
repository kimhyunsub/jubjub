package com.jupjup.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * 줍줍 공통 API 응답 포맷.
 * 웹/앱 공용 — 절대 웹 전용 필드를 추가하지 말 것.
 *
 * <pre>
 * {
 *   "success": true,
 *   "data": { ... },
 *   "message": null,
 *   "timestamp": "2024-01-01T00:00:00Z"
 * }
 * </pre>
 *
 * @param <T> 응답 데이터 타입
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ApiResponse<T>(
        boolean success,
        T data,
        String message,
        Instant timestamp
) {

    /** 성공 응답 (data 포함, message 포함). */
    public static <T> ApiResponse<T> of(T data, String message) {
        return new ApiResponse<>(true, data, message, Instant.now());
    }

    /** 성공 응답 (data 포함) */
    public static <T> ApiResponse<T> ok(T data) {
        return of(data, null);
    }

    /** 성공 응답 (data 없음 — 삭제, 생성 확인 등) */
    public static <T> ApiResponse<T> ok() {
        return new ApiResponse<>(true, null, null, Instant.now());
    }

    /** 실패 응답 */
    public static <T> ApiResponse<T> fail(String message) {
        return new ApiResponse<>(false, null, message, Instant.now());
    }
}
