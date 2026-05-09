package com.jupjup.item.service;

import com.jupjup.bid.repository.BidHistoryRepository;
import com.jupjup.common.exception.InvalidRequestException;
import com.jupjup.common.response.PageMeta;
import com.jupjup.item.domain.CurationType;
import com.jupjup.item.domain.Item;
import com.jupjup.item.dto.ItemDetailResponse;
import com.jupjup.item.dto.ItemListResponse;
import com.jupjup.item.dto.ItemSearchRequest;
import com.jupjup.item.dto.ItemSummaryResponse;
import com.jupjup.item.mapper.ItemMapper;
import com.jupjup.item.repository.ItemQueryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 공매 물건 서비스.
 * 온비드 API 호출 없음 — 스케줄러가 수집한 DB 데이터를 서빙.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemQueryRepository  itemQueryRepository;
    private final ItemMapper           itemMapper;
    private final ItemDetailReader     itemDetailReader;
    private final BidHistoryRepository bidHistoryRepository;

    /**
     * 공매 물건 목록 조회.
     *
     * <p>비즈니스 검증 규칙:
     * <ul>
     *   <li>sigungu 단독 사용 불가</li>
     *   <li>minPrice &gt;= maxPrice 불가</li>
     * </ul>
     * </p>
     */
    @Transactional(readOnly = true)
    public ItemListResponse searchItems(ItemSearchRequest req) {
        validateRequest(req);
        return queryList(req, null);
    }

    /**
     * 큐레이션 목록 조회 — {@code /items/new}, {@code /items/closing-soon},
     * {@code /items/half-price}.
     *
     * <p>큐레이션 조건/정렬은 Repository 가 강제하며, {@code req.sort} 는 무시된다.
     * 시도/시군구/가격/페이지 필터는 일반 검색과 동일하게 적용한다.</p>
     */
    @Transactional(readOnly = true)
    public ItemListResponse findCurated(CurationType curation, ItemSearchRequest req) {
        validateRequest(req);
        return queryList(req, curation);
    }

    private ItemListResponse queryList(ItemSearchRequest req, CurationType curation) {
        long offset = (long) (req.getPage() - 1) * req.getSize();

        List<Item> items = itemQueryRepository.findItems(
                req.getSido(),
                req.getSigungu(),
                req.getMinPrice(),
                req.getMaxPrice(),
                req.getFailCount(),
                req.getStatus(),
                req.getSort(),
                curation,
                offset,
                req.getSize()
        );

        long totalCount = itemQueryRepository.countItems(
                req.getSido(),
                req.getSigungu(),
                req.getMinPrice(),
                req.getMaxPrice(),
                req.getFailCount(),
                req.getStatus(),
                curation
        );

        List<ItemSummaryResponse> initial = items.stream()
                .map(itemMapper::toSummaryResponse)
                .toList();

        // bid_history 기반 fallback — Item.minBidPrice 가 비어 있는 row 만 마지막 회차 비율로 합성
        List<ItemSummaryResponse> dtos = applyLatestRoundFallback(initial);

        PageMeta pageMeta = PageMeta.of(req.getPage(), req.getSize(), totalCount);

        log.debug("Item list: curation={}, sido={}, sigungu={}, sort={}, page={}, totalCount={}",
                curation, req.getSido(), req.getSigungu(), req.getSort(), req.getPage(), totalCount);

        return new ItemListResponse(dtos, pageMeta);
    }

    /**
     * 공매 물건 상세 단건 조회 — 캐시 계층.
     *
     * <ul>
     *   <li>캐시 히트: {@link ItemDetailReader} 호출 없이 캐시 결과 반환
     *       (트랜잭션 불필요)</li>
     *   <li>캐시 미스: {@link ItemDetailReader#read(String)} 호출 →
     *       {@code @Transactional(readOnly=true)} 가 별도 빈 프록시에서 적용됨</li>
     *   <li>detailCollected=true  → 200 + 완전 데이터</li>
     *   <li>detailCollected=false → 206 + 부분 데이터 + 수집 중 메시지</li>
     *   <li>SOLD / CANCELLED 도 200으로 노출 (통계/공유 대응)</li>
     *   <li>미존재 thngNo → 404</li>
     * </ul>
     *
     * <p>206 메시지가 상태 메시지보다 우선한다.</p>
     */
    @Cacheable(value = "itemDetail", key = "#thngNo")
    public ItemDetailServiceResult getItemDetail(String thngNo) {
        return itemDetailReader.read(thngNo);
    }

    // ----------------------------------------------------------------
    // Inner record
    // ----------------------------------------------------------------

    /**
     * 서비스 계층 내부 결과 캡슐.
     * Controller 가 HttpStatus 를 결정하는 데 필요한 정보를 함께 전달한다.
     */
    public record ItemDetailServiceResult(
            ItemDetailResponse data,
            String message,
            boolean isPartial
    ) {}

    // ----------------------------------------------------------------
    // Private helpers
    // ----------------------------------------------------------------

    private void validateRequest(ItemSearchRequest req) {
        if (req.getSigungu() != null && req.getSido() == null) {
            throw new InvalidRequestException("시도(sido) 없이 시군구(sigungu)만 단독으로 사용할 수 없습니다.");
        }
        // minPrice=0 은 "하한 없음" 의미이므로 maxPrice 비교에서 제외
        if (req.getMinPrice() != null && req.getMaxPrice() != null
                && req.getMinPrice() != 0L
                && req.getMinPrice() >= req.getMaxPrice()) {
            throw new InvalidRequestException("minPrice는 maxPrice보다 작아야 합니다.");
        }
    }

    /**
     * Item.minBidPrice / failCount 가 비어 있는 row 에 대해 bid_history 기반 fallback 합성.
     *  - minBidPrice: 최신 회차 lowstBidRatio × appraisalPrice
     *  - reductionRate: 동일 비율
     *  - failCount: bid_history 의 "유찰" row 카운트 (차세대 bidPrgnNft 가 항상 1로 와서 stale)
     */
    private List<ItemSummaryResponse> applyLatestRoundFallback(List<ItemSummaryResponse> initial) {
        // 모든 thngNo 에 대해 한 번에 batch 조회 (failCount 는 minBidPrice 와 무관하게 늘 적용 가치 있음)
        List<String> allThngNos = initial.stream()
                .map(ItemSummaryResponse::thngNo)
                .toList();
        if (allThngNos.isEmpty()) return initial;

        Map<String, BigDecimal> ratioMap = new HashMap<>();
        for (Object[] row : bidHistoryRepository.findLatestRatioByThngNoIn(allThngNos)) {
            ratioMap.put((String) row[0], (BigDecimal) row[1]);
        }
        Map<String, Integer> failMap = new HashMap<>();
        for (Object[] row : bidHistoryRepository.countFailedRoundsByThngNoIn(allThngNos)) {
            failMap.put((String) row[0], ((Number) row[1]).intValue());
        }
        if (ratioMap.isEmpty() && failMap.isEmpty()) return initial;

        return initial.stream().map(d -> {
            BigDecimal ratio = ratioMap.get(d.thngNo());
            Integer    fails = failMap.get(d.thngNo());

            Long       newMinBid = d.minBidPrice();
            BigDecimal newRate   = d.reductionRate();
            Integer    newFail   = d.failCount();

            // 가격 fallback — 이미 값 있으면 건드리지 않음
            boolean priceMissing = (newMinBid == null || newMinBid == 0L)
                    && d.appraisalPrice() != null;
            if (priceMissing && ratio != null && ratio.signum() > 0) {
                newMinBid = BigDecimal.valueOf(d.appraisalPrice())
                        .multiply(ratio)
                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                        .longValueExact();
                newRate = ratio.setScale(2, RoundingMode.HALF_UP);
            }

            // 유찰 횟수 fallback — bid_history 카운트가 있으면 그 값으로 덮어씀(=실제 진행 수)
            if (fails != null && fails > 0) {
                newFail = fails;
            }

            // 변경 없으면 그대로
            if (newMinBid == d.minBidPrice() && newRate == d.reductionRate()
                    && newFail.equals(d.failCount())) {
                return d;
            }

            return new ItemSummaryResponse(
                    d.thngNo(),
                    d.itemName(),
                    d.sido(),
                    d.sigungu(),
                    d.eupMyunDong(),
                    d.itemAddress(),
                    d.appraisalPrice(),
                    newMinBid,
                    newRate,
                    newFail,
                    d.bidStartDt(),
                    d.bidEndDt(),
                    d.status(),
                    d.thumbnailUrl()
            );
        }).toList();
    }
}
