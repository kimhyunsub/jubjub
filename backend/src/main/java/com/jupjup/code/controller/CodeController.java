package com.jupjup.code.controller;

import com.jupjup.code.dto.RegionResponse;
import com.jupjup.code.service.RegionService;
import com.jupjup.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 코드 컨트롤러 — 지역 코드 조회.
 */
@RestController
@RequestMapping("/api/v1/codes")
@RequiredArgsConstructor
public class CodeController {

    private final RegionService regionService;

    /**
     * GET /api/v1/codes/regions
     * 시도/시군구 지역 코드 목록 조회. 24h Caffeine 캐시 적용.
     */
    @GetMapping("/regions")
    public ApiResponse<RegionResponse> getRegions() {
        return ApiResponse.ok(regionService.getRegions());
    }
}
