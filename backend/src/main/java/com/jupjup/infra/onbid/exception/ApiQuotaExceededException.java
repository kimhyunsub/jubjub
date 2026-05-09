package com.jupjup.infra.onbid.exception;

/**
 * 온비드 API 일일 할당량 초과 예외.
 *
 * <p>스케줄러: 현재 페이지에서 중단, 다음날 이어서 수집.</p>
 * <p>Cache-Aside: 502 응답 + 메시지 반환.</p>
 */
public class ApiQuotaExceededException extends RuntimeException {

    public ApiQuotaExceededException(String message) {
        super(message);
    }
}
