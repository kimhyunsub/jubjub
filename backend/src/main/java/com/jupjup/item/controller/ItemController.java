package com.jupjup.item.controller;

import com.jupjup.common.response.ApiResponse;
import com.jupjup.item.domain.CurationType;
import com.jupjup.item.dto.ItemDetailResponse;
import com.jupjup.item.dto.ItemListResponse;
import com.jupjup.item.dto.ItemSearchRequest;
import com.jupjup.item.dto.AppraisalResponse;
import com.jupjup.item.dto.RightsResponse;
import com.jupjup.item.dto.ScheduleResponse;
import com.jupjup.item.dto.TenantsResponse;
import com.jupjup.item.service.ItemAppraisalService;
import com.jupjup.item.service.ItemRightsService;
import com.jupjup.item.service.ItemScheduleService;
import com.jupjup.item.service.ItemService;
import com.jupjup.item.service.ItemTenantsService;
import com.jupjup.item.service.ItemThumbnailService;
import com.jupjup.item.service.ItemService.ItemDetailServiceResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * 공매 물건 컨트롤러.
 * 엔티티 직접 반환 없음 — 모든 응답은 ApiResponse 래핑.
 */
@RestController
@RequestMapping("/api/v1/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService          itemService;
    private final ItemScheduleService  itemScheduleService;
    private final ItemRightsService    itemRightsService;
    private final ItemAppraisalService itemAppraisalService;
    private final ItemTenantsService   itemTenantsService;
    private final ItemThumbnailService itemThumbnailService;

    /**
     * GET /api/v1/items
     * 공매 물건 목록 조회 (필터/정렬/페이지네이션).
     */
    @GetMapping
    public ApiResponse<ItemListResponse> getItems(@ModelAttribute @Valid ItemSearchRequest request) {
        return ApiResponse.ok(itemService.searchItems(request));
    }

    /**
     * GET /api/v1/items/new — 신규 등록 (최근 7일).
     * 정렬: createdAt DESC. 사용자 sort 파라미터는 무시.
     */
    @GetMapping("/new")
    public ApiResponse<ItemListResponse> getNewItems(@ModelAttribute @Valid ItemSearchRequest request) {
        return ApiResponse.ok(itemService.findCurated(CurationType.NEW, request));
    }

    /**
     * GET /api/v1/items/closing-soon — 마감임박 (지금 ~ 7일 이내).
     * 정렬: bidEndDt ASC.
     */
    @GetMapping("/closing-soon")
    public ApiResponse<ItemListResponse> getClosingSoonItems(@ModelAttribute @Valid ItemSearchRequest request) {
        return ApiResponse.ok(itemService.findCurated(CurationType.CLOSING_SOON, request));
    }

    /**
     * GET /api/v1/items/half-price — 50% 체감 (reductionRate ≤ 50).
     * 정렬: reductionRate ASC (체감 큰 순).
     */
    @GetMapping("/half-price")
    public ApiResponse<ItemListResponse> getHalfPriceItems(@ModelAttribute @Valid ItemSearchRequest request) {
        return ApiResponse.ok(itemService.findCurated(CurationType.HALF_PRICE, request));
    }

    /**
     * GET /api/v1/items/{thngNo}
     * 공매 물건 상세 단건 조회.
     *
     * <ul>
     *   <li>detail_collected=true  → 200 OK</li>
     *   <li>detail_collected=false → 206 Partial Content</li>
     *   <li>미존재 thngNo          → 404 (GlobalExceptionHandler 처리)</li>
     * </ul>
     */
    @GetMapping("/{thngNo}")
    public ResponseEntity<ApiResponse<ItemDetailResponse>> getItemDetail(@PathVariable String thngNo) {
        ItemDetailServiceResult result = itemService.getItemDetail(thngNo);
        HttpStatus status = result.isPartial() ? HttpStatus.PARTIAL_CONTENT : HttpStatus.OK;
        return ResponseEntity
                .status(status)
                .body(ApiResponse.of(result.data(), result.message()));
    }

    /**
     * GET /api/v1/items/{thngNo}/schedule — 회차별 공매 일정.
     * 과거 회차는 BidHistory, 현재 진행 회차는 Item 의 입찰 시작/마감 일자에서 합성한다.
     */
    @GetMapping("/{thngNo}/schedule")
    public ApiResponse<ScheduleResponse> getSchedule(@PathVariable String thngNo) {
        return ApiResponse.ok(itemScheduleService.getSchedule(thngNo));
    }

    /**
     * GET /api/v1/items/{thngNo}/rights — 등기권리 목록.
     * detail 미수집 상태에서는 빈 리스트 + dataComplete=false 로 응답한다.
     */
    @GetMapping("/{thngNo}/rights")
    public ApiResponse<RightsResponse> getRights(@PathVariable String thngNo) {
        return ApiResponse.ok(itemRightsService.getRights(thngNo));
    }

    /**
     * GET /api/v1/items/{thngNo}/appraisal — 감정평가 이력.
     * detail 미수집 상태에서는 빈 리스트 + dataComplete=false.
     */
    @GetMapping("/{thngNo}/appraisal")
    public ApiResponse<AppraisalResponse> getAppraisal(@PathVariable String thngNo) {
        return ApiResponse.ok(itemAppraisalService.getAppraisal(thngNo));
    }

    /**
     * GET /api/v1/items/{thngNo}/tenants — 임대차정보.
     * detail 미수집 상태에서는 빈 리스트 + dataComplete=false.
     */
    @GetMapping("/{thngNo}/tenants")
    public ApiResponse<TenantsResponse> getTenants(@PathVariable String thngNo) {
        return ApiResponse.ok(itemTenantsService.getTenants(thngNo));
    }

    /**
     * GET /api/v1/items/{thngNo}/thumbnail — 첫 사진을 image/* 로 프록시.
     * onbid 응답이 octet-stream 으로 와서 브라우저 직접 표시가 안 되는 문제를
     * 백엔드가 매직 바이트 sniff 후 Content-Type 을 재포장해 해결한다.
     */
    @GetMapping("/{thngNo}/thumbnail")
    public ResponseEntity<byte[]> getThumbnail(@PathVariable String thngNo) {
        return toImageResponse(itemThumbnailService.fetchFirstPhoto(thngNo));
    }

    /**
     * GET /api/v1/items/{thngNo}/photos/{idx} — idx 번째 사진 프록시.
     * 갤러리에서 사용. 동일한 octet-stream 재포장 로직.
     */
    @GetMapping("/{thngNo}/photos/{idx}")
    public ResponseEntity<byte[]> getPhoto(
            @PathVariable String thngNo,
            @PathVariable int idx
    ) {
        return toImageResponse(itemThumbnailService.fetchPhoto(thngNo, idx));
    }

    private static ResponseEntity<byte[]> toImageResponse(
            java.util.Optional<ItemThumbnailService.Thumbnail> result
    ) {
        return result
                .map(t -> ResponseEntity.ok()
                        .contentType(t.contentType())
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                        .body(t.bytes()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
