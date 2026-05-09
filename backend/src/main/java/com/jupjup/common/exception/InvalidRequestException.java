package com.jupjup.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 클라이언트 요청 파라미터가 비즈니스 규칙을 위반할 때 사용.
 * HTTP 400 매핑.
 */
public class InvalidRequestException extends JubjubException {

    public InvalidRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }
}
