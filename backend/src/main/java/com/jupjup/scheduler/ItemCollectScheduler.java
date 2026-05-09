package com.jupjup.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 온비드 데이터 수집 스케줄러.
 *
 * <p>환경변수 {@code SCHEDULER_ENABLED=true} 일 때만 활성화된다.
 * 로컬/CI 환경에서 실수로 할당량을 소진하는 것을 방지하기 위해
 * {@code application.yml} 기본값은 {@code false} 이다.</p>
 *
 * <p>모든 cron은 {@code Asia/Seoul} 기준이다.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "scheduler.enabled", havingValue = "true", matchIfMissing = false)
public class ItemCollectScheduler {

    private final ItemCollectService collectService;

    /**
     * 마감된 ACTIVE 물건을 EXPIRED 로 전이.
     * 매일 새벽 1:30 실행 — 목록 수집(2시) 직전.
     * 외부 API 호출 없음, 할당량 무관.
     */
    @Scheduled(cron = "0 30 1 * * *", zone = "Asia/Seoul")
    public void expireOverdueItems() {
        log.info("[스케줄러] 만료 전이 시작");
        try {
            int count = collectService.expireOverdueItems();
            log.info("[스케줄러] 만료 전이 완료: {}건", count);
        } catch (Exception e) {
            log.error("[스케줄러] 만료 전이 오류", e);
        }
    }

    /**
     * 아파트 공매 전체 목록 upsert.
     * 매일 새벽 2시 실행 — 전날 변경된 공매 상태를 반영.
     */
    @Scheduled(cron = "0 0 2 * * *", zone = "Asia/Seoul")
    public void collectApartmentList() {
        log.info("[스케줄러] 아파트 목록 수집 시작");
        try {
            int count = collectService.collectApartmentList();
            log.info("[스케줄러] 아파트 목록 수집 완료: {}건", count);
        } catch (Exception e) {
            log.error("[스케줄러] 아파트 목록 수집 오류", e);
        }
    }

    /**
     * 상세 미수집 물건 보완 수집.
     * 매일 새벽 3시 실행 — 목록 수집 후 1시간 뒤.
     */
    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Seoul")
    public void collectItemDetails() {
        log.info("[스케줄러] 상세 수집 시작");
        try {
            int count = collectService.collectPendingDetails();
            log.info("[스케줄러] 상세 수집 완료: {}건", count);
        } catch (Exception e) {
            log.error("[스케줄러] 상세 수집 오류", e);
        }
    }

    /**
     * 당일 낙찰 결과 반영.
     * 매일 오전 10시 실행.
     */
    @Scheduled(cron = "0 0 10 * * *", zone = "Asia/Seoul")
    public void collectBidHistory() {
        log.info("[스케줄러] 입찰이력 수집 시작");
        try {
            int count = collectService.collectBidHistory();
            log.info("[스케줄러] 입찰이력 수집 완료: {}건", count);
        } catch (Exception e) {
            log.error("[스케줄러] 입찰이력 수집 오류", e);
        }
    }

    /**
     * 온비드 코드(시도/시군구) 월 1회 갱신.
     * 매월 1일 새벽 1시 실행.
     */
    @Scheduled(cron = "0 0 1 1 * *", zone = "Asia/Seoul")
    public void collectCodes() {
        log.info("[스케줄러] 코드 수집 시작");
        try {
            collectService.collectCodes();
        } catch (Exception e) {
            log.error("[스케줄러] 코드 수집 오류", e);
        }
    }
}
