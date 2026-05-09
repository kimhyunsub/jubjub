package com.jupjup.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 줍줍 도메인 예외 기반 클래스.
 * 모든 비즈니스 예외는 이 클래스를 상속한다.
 */
public class JubjubException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public JubjubException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public JubjubException(HttpStatus status, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
