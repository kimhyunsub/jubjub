package com.jupjup.admin.controller;

import com.jupjup.admin.dto.CollectTriggerRequest;
import com.jupjup.admin.dto.CollectTriggerResponse;
import com.jupjup.common.response.ApiResponse;
import com.jupjup.config.CacheConfig;
import com.jupjup.infra.onbid.ApiQuotaManager;
import com.jupjup.scheduler.ItemCollectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/**
 * 관리자 전용 API 컨트롤러.
 *
 * <p><strong>보안 주의:</strong> X-Admin-Token 헤더로 최소한의 인증만 수행한다.
 * Phase 2 에서 Spring Security + RBAC 으로 교체할 것.</p>
 *
 * <p>이 컨트롤러는 운영/로컬에서 초기 데이터 적재 및 디버깅 목적으로만 사용한다.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ItemCollectService collectService;
    private final ApiQuotaManager    quotaManager;
    private final CacheManager       cacheManager;

    @Value("${admin.trigger-token:}")
    private String adminTriggerToken;

    /**
     * 수동 수집 트리거.
     *
     * <pre>
     * POST /api/v1/admin/collect/trigger
     * Header: X-Admin-Token: {token}
     * Body: { "target": "LIST" | "DETAIL" | "BOTH" }
     * </pre>
     */
    @PostMapping("/collect/trigger")
    public ResponseEntity<ApiResponse<CollectTriggerResponse>> trigger(
            @RequestHeader(value = "X-Admin-Token", required = false) String token,
            @Valid @RequestBody CollectTriggerRequest request
    ) {
        if (!isValidToken(token)) {
            log.warn("Admin 트리거 인증 실패: 유효하지 않은 토큰");
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.fail("유효하지 않은 Admin 토큰입니다."));
        }

        log.info("Admin 수집 트리거: target={}", request.target());

        int collected = 0;
        int failed    = 0;

        try {
            collected = switch (request.target()) {
                case LIST        -> collectService.collectApartmentList();
                case DETAIL      -> collectService.collectPendingDetails();
                case BID_HISTORY -> collectService.collectBidHistory();
                case EXPIRE      -> collectService.expireOverdueItems();
                case BOTH        -> {
                    int listCount   = collectService.collectApartmentList();
                    int detailCount = collectService.collectPendingDetails();
                    yield listCount + detailCount;
                }
            };
        } catch (Exception e) {
            failed = 1;
            log.error("Admin 수집 트리거 실행 중 오류: target={}", request.target(), e);
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.fail("수집 중 오류 발생: " + e.getMessage()));
        }

        CollectTriggerResponse response = CollectTriggerResponse.of(
                collected, failed, quotaManager.getQuotaLeft()
        );

        log.info("Admin 수집 트리거 완료: collected={}, failed={}, quotaLeft={}",
                collected, failed, quotaManager.getQuotaLeft());

        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    /**
     * 단일 물건 상세 캐시 evict.
     *
     * <p>JPA 경로가 아닌 수단(Flyway 시드, 수동 SQL, DB GUI 편집)으로 item 을 수정했을 때
     * 사용한다. 정상적인 스케줄러/수집 경로는 이미 자동 evict 된다.</p>
     *
     * <pre>
     * POST /api/v1/admin/cache/items/{thngNo}/evict
     * Header: X-Admin-Token: {token}
     * </pre>
     */
    @PostMapping("/cache/items/{thngNo}/evict")
    public ResponseEntity<ApiResponse<Map<String, Object>>> evictItemDetailCache(
            @RequestHeader(value = "X-Admin-Token", required = false) String token,
            @PathVariable String thngNo
    ) {
        if (!isValidToken(token)) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.fail("유효하지 않은 Admin 토큰입니다."));
        }

        Cache cache = cacheManager.getCache(CacheConfig.CACHE_ITEM_DETAIL);
        boolean existed = cache != null && cache.evictIfPresent(thngNo);

        log.info("Admin 캐시 evict: cache={}, key={}, existed={}",
                CacheConfig.CACHE_ITEM_DETAIL, thngNo, existed);

        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "cache", CacheConfig.CACHE_ITEM_DETAIL,
                "key", thngNo,
                "existed", existed
        )));
    }

    /**
     * 모든 캐시 전체 evict — items, itemDetail, regions 포함.
     *
     * <pre>
     * POST /api/v1/admin/cache/evict-all
     * Header: X-Admin-Token: {token}
     * </pre>
     */
    @PostMapping("/cache/evict-all")
    public ResponseEntity<ApiResponse<Map<String, Object>>> evictAllCaches(
            @RequestHeader(value = "X-Admin-Token", required = false) String token
    ) {
        if (!isValidToken(token)) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.fail("유효하지 않은 Admin 토큰입니다."));
        }

        int cleared = 0;
        for (String name : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
                cleared++;
            }
        }

        log.info("Admin 캐시 전체 evict 완료: cleared={}", cleared);

        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "clearedCaches", cleared,
                "names", cacheManager.getCacheNames()
        )));
    }

    // ----------------------------------------------------------------
    // Private helpers
    // ----------------------------------------------------------------

    private boolean isValidToken(String token) {
        if (adminTriggerToken == null || adminTriggerToken.isBlank()) {
            log.error("ADMIN_TRIGGER_TOKEN 환경변수가 설정되지 않았습니다. Admin API 비활성화.");
            return false;
        }
        if (token == null || token.isBlank()) {
            return false;
        }
        // Timing-safe comparison — String.equals 는 early-exit 으로 timing attack 가능
        return MessageDigest.isEqual(
                adminTriggerToken.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8)
        );
    }
}
