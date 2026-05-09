package com.jupjup.bid.controller;

import com.jupjup.bid.dto.BidRateStatsRequest;
import com.jupjup.bid.dto.BidRateStatsResponse;
import com.jupjup.bid.service.BidStatsService;
import com.jupjup.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 낙찰가율 통계 컨트롤러.
 *
 * <p>스펙: {@code docs/mvp-spec.md} Phase 2 — {@code GET /api/v1/stats/bid-rate}.</p>
 */
@RestController
@RequestMapping("/api/v1/stats")
@RequiredArgsConstructor
public class BidStatsController {

    private final BidStatsService bidStatsService;

    /**
     * GET /api/v1/stats/bid-rate
     *
     * <p>지역별 낙찰가율 통계.
     * {@code sido} 미지정이면 전국 시도 단위, 지정이면 해당 시도 내 시군구 단위로 집계한다.</p>
     */
    @GetMapping("/bid-rate")
    public ApiResponse<BidRateStatsResponse> getBidRateStats(
            @ModelAttribute @Valid BidRateStatsRequest request) {
        return ApiResponse.ok(bidStatsService.getBidRateStats(request));
    }
}
