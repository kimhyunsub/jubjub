package com.jupjup.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 요청한 리소스를 DB에서 찾을 수 없을 때 사용.
 * HTTP 404 매핑.
 */
public class ResourceNotFoundException extends JubjubException {

    public ResourceNotFoundException(String resourceName, Object id) {
        super(
            HttpStatus.NOT_FOUND,
            "RESOURCE_NOT_FOUND",
            resourceName + " not found: " + id
        );
    }

    /** 사용자 노출용 메시지를 직접 지정하는 생성자. */
    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message);
    }
}
