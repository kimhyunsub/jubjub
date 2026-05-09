package com.jupjup.infra.onbid;

import com.jupjup.infra.onbid.exception.ApiQuotaExceededException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 온비드 API 일일 호출 횟수 관리.
 *
 * <p>개발계정 한도: 1,000건/일. 기본 안전 마진 100건을 빼서 900건으로 설정.</p>
 * <p>환경변수 {@code ONBID_DAILY_LIMIT} 으로 오버라이드 가능.</p>
 *
 * <p>카운터는 자정(Asia/Seoul) 에 자동 리셋되며,
 * 한도 초과 시 {@link ApiQuotaExceededException} 을 던진다.</p>
 */
@Slf4j
@Component
public class ApiQuotaManager {

    private final AtomicInteger dailyCount = new AtomicInteger(0);

    @Value("${onbid.api.daily-limit:900}")
    private int dailyLimit;

    /**
     * 호출 가능 여부 확인 후 카운터 증가.
     *
     * @throws ApiQuotaExceededException 한도 초과 시
     */
    public void checkQuota() {
        int current = dailyCount.incrementAndGet();
        if (current > dailyLimit) {
            dailyCount.decrementAndGet(); // 초과분 롤백
            log.warn("온비드 API 일일 할당량 초과: 현재={}, 한도={}", current - 1, dailyLimit);
            throw new ApiQuotaExceededException(
                    "온비드 API 일일 할당량(%d건)을 초과했습니다. 현재 호출 수: %d".formatted(dailyLimit, current - 1)
            );
        }
        if (current % 100 == 0) {
            log.info("온비드 API 호출 현황: {}/{}", current, dailyLimit);
        }
    }

    /** 현재 호출 횟수 조회 (모니터링/어드민 전용) */
    public int getCurrentCount() {
        return dailyCount.get();
    }

    /** 잔여 할당량 조회 */
    public int getQuotaLeft() {
        return Math.max(0, dailyLimit - dailyCount.get());
    }

    /** 자정 리셋 (Asia/Seoul 기준) */
    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void resetCounter() {
        int prev = dailyCount.getAndSet(0);
        log.info("온비드 API 일일 할당량 리셋: 전날 사용량={}", prev);
    }
}
