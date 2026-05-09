package com.jupjup.scheduler.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 스케줄러 수집 실행 이력 엔티티.
 *
 * <p>각 수집 작업 시작 시 {@link #start(String)} 으로 생성,
 * 완료 시 {@link #success(int)} 또는 {@link #fail(String)} 으로 상태 업데이트.</p>
 */
@Entity
@Table(name = "collect_log")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CollectLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "collect_type", nullable = false, length = 50)
    private String collectType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CollectStatus status;

    @Column(name = "collected_count")
    private Integer collectedCount;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    // ----------------------------------------------------------------
    // Factory methods
    // ----------------------------------------------------------------

    /** 수집 시작 시 호출. 상태 = RUNNING. */
    public static CollectLog start(String collectType) {
        CollectLog log = new CollectLog();
        log.collectType = collectType;
        log.status = CollectStatus.RUNNING;
        log.startedAt = Instant.now();
        return log;
    }

    // ----------------------------------------------------------------
    // State transitions
    // ----------------------------------------------------------------

    /** 수집 성공 처리. */
    public void success(int collectedCount) {
        this.status = CollectStatus.SUCCESS;
        this.collectedCount = collectedCount;
        this.finishedAt = Instant.now();
    }

    /** 수집 실패 처리. */
    public void fail(String errorMessage) {
        this.status = CollectStatus.FAIL;
        this.errorMessage = truncate(errorMessage, 1000);
        this.finishedAt = Instant.now();
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private static String truncate(String s, int maxLen) {
        if (s == null) return null;
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
