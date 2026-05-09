package com.jupjup.bid.controller;

import com.jupjup.bid.dto.BidHistoryListResponse;
import com.jupjup.bid.service.BidHistoryService;
import com.jupjup.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 입찰이력 컨트롤러.
 *
 * <p>URL 은 {@code /api/v1/items/{thngNo}/...} 로 item 스코프 하위에 있지만,
 * 비즈니스 로직 / 도메인은 bid 모듈에 속하므로 컨트롤러도 bid 패키지에 둔다.</p>
 */
@RestController
@RequestMapping("/api/v1/items")
@RequiredArgsConstructor
public class BidHistoryController {

    private final BidHistoryService bidHistoryService;

    /**
     * GET /api/v1/items/{thngNo}/bid-history — 회차별 입찰이력.
     * 미존재 thngNo 는 404, 이력이 없는 thngNo 는 빈 리스트로 200.
     */
    @GetMapping("/{thngNo}/bid-history")
    public ApiResponse<BidHistoryListResponse> getBidHistory(@PathVariable String thngNo) {
        return ApiResponse.ok(bidHistoryService.getBidHistory(thngNo));
    }
}
