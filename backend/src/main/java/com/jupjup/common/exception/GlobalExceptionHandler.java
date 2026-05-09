package com.jupjup.common.exception;

import com.jupjup.common.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * 전역 예외 처리기.
 * 모든 예외를 ApiResponse 포맷으로 래핑하여 반환한다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 도메인 예외 처리 */
    @ExceptionHandler(JubjubException.class)
    public ResponseEntity<ApiResponse<Void>> handleJubjubException(JubjubException ex) {
        log.warn("Business exception: [{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity
            .status(ex.getStatus())
            .body(ApiResponse.fail(ex.getMessage()));
    }

    /**
     * Bean Validation 실패 처리.
     * - @RequestBody + @Valid → MethodArgumentNotValidException (BindException 의 서브클래스)
     * - @ModelAttribute + @Valid → BindException (GET 쿼리파라미터 바인딩)
     * MethodArgumentNotValidException 은 BindException 을 상속하므로 단일 핸들러로 처리 가능.
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiResponse<Void>> handleBindException(BindException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .map(FieldError::getDefaultMessage)
            .collect(Collectors.joining(", "));
        // 필드 오류가 없으면 글로벌 오류 메시지 사용
        if (message.isBlank()) {
            message = ex.getBindingResult().getAllErrors().stream()
                .map(e -> e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        }
        log.warn("Validation/binding failed: {}", message);
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(message));
    }

    /**
     * Enum 바인딩 실패 처리 (예: sort=INVALID_VALUE).
     * @RequestParam 단독 바인딩 실패 시 발생.
     * @ModelAttribute 내 Enum 필드 실패는 BindException 으로 처리.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String message = String.format("'%s' 파라미터 값 '%s'이(가) 허용되지 않습니다.",
                ex.getName(), ex.getValue());
        log.warn("Type mismatch: {}", message);
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(message));
    }

    /**
     * 요청 본문 파싱 실패 처리.
     * - JSON 문법 오류
     * - 존재하지 않는 enum 값 (예: target="INVALID")
     * - 타입 불일치 (예: 숫자 필드에 문자열)
     * 모두 클라이언트의 잘못된 요청이므로 400 을 반환한다.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException ex) {
        log.warn("Request body parse failed: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail("요청 본문 형식이 올바르지 않습니다."));
    }

    /** 그 외 예상치 못한 예외 처리 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception ex) {
        log.error("Unexpected error", ex);
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.fail("서버 내부 오류가 발생했습니다."));
    }
}
