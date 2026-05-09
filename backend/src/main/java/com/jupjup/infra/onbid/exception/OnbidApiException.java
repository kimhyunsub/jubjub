package com.jupjup.infra.onbid.exception;

/**
 * 온비드 API 호출 실패 예외.
 *
 * <p>HTTP 오류, JSON 역직렬화 오류, 온비드 resultCode != "00" 등.</p>
 *
 * <p>{@link #isPermanent()} 가 true 면 해당 매물은 외부에서 영구 결손으로 간주하고
 * 호출 측에서 재시도를 중단한다 (예: detailCollected=true 마킹).</p>
 */
public class OnbidApiException extends RuntimeException {

    private final boolean permanent;

    public OnbidApiException(String message) {
        this(message, null, false);
    }

    public OnbidApiException(String message, Throwable cause) {
        this(message, cause, false);
    }

    public OnbidApiException(String message, Throwable cause, boolean permanent) {
        super(message, cause);
        this.permanent = permanent;
    }

    public static OnbidApiException permanent(String message) {
        return new OnbidApiException(message, null, true);
    }

    public boolean isPermanent() {
        return permanent;
    }
}
