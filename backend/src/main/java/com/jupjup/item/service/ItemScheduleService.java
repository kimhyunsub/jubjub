package com.jupjup.item.service;

import com.jupjup.bid.domain.BidHistory;
import com.jupjup.bid.repository.BidHistoryRepository;
import com.jupjup.common.exception.ResourceNotFoundException;
import com.jupjup.item.domain.Item;
import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.dto.ScheduleEntryResponse;
import com.jupjup.item.dto.ScheduleResponse;
import com.jupjup.item.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 공매 일정 서비스 — {@code GET /api/v1/items/{thngNo}/schedule}.
 *
 * <p>일정은 두 source 를 합성한다:
 * <ol>
 *   <li>이미 개찰된 회차 — {@link BidHistory}</li>
 *   <li>현재 진행 회차 — {@link Item#getBidStartDt()} / {@link Item#getBidEndDt()}.
 *       {@code Item.status} 가 {@link ItemStatus#ACTIVE} 또는 {@link ItemStatus#FAILED}
 *       이고, BidHistory 에 동일 회차가 없을 때만 추가한다.</li>
 * </ol>
 * 회차 번호는 {@code Item.failCount + 1} 로 추정 — 현재 회차의 round 가 BidHistory 에 이미 존재하면
 * 이미 개찰된 row 가 있다는 의미이므로 중복 추가하지 않는다.</p>
 */
@Service
@RequiredArgsConstructor
public class ItemScheduleService {

    private final ItemRepository       itemRepository;
    private final BidHistoryRepository bidHistoryRepository;

    @Transactional(readOnly = true)
    public ScheduleResponse getSchedule(String thngNo) {
        Item item = itemRepository.findByThngNo(thngNo)
                .orElseThrow(() -> new ResourceNotFoundException("Item", thngNo));

        List<BidHistory> history = bidHistoryRepository.findByThngNoOrderByBidDateDesc(thngNo);

        List<ScheduleEntryResponse> entries = new ArrayList<>(history.size() + 1);
        for (BidHistory h : history) {
            entries.add(new ScheduleEntryResponse(
                    h.getBidRound(),
                    null,
                    null,
                    h.getBidDate(),
                    h.getBidResult(),
                    h.getWinningPrice(),
                    deriveMinBidPrice(h, item.getAppraisalPrice()),
                    h.getBidCount()
            ));
        }

        appendCurrentRoundIfMissing(item, history, entries);

        entries.sort(Comparator.comparing(
                ScheduleEntryResponse::round,
                Comparator.nullsLast(Integer::compareTo)));

        return new ScheduleResponse(thngNo, entries.size(), entries);
    }

    /**
     * Item 의 현재 진행 회차를 schedule 에 추가한다.
     * BidHistory 에 같은 round 가 이미 있으면 (이미 개찰된 회차) 추가하지 않는다.
     * SOLD/CANCELLED 상태도 BidHistory 가 진실의 원천이므로 추가하지 않는다.
     */
    private static void appendCurrentRoundIfMissing(Item item,
                                                    List<BidHistory> history,
                                                    List<ScheduleEntryResponse> entries) {
        if (item.getStatus() != ItemStatus.ACTIVE && item.getStatus() != ItemStatus.FAILED) {
            return;
        }
        if (item.getBidStartDt() == null && item.getBidEndDt() == null) {
            return;
        }
        int currentRound = (item.getFailCount() == null ? 0 : item.getFailCount()) + 1;

        Set<Integer> existing = history.stream()
                .map(BidHistory::getBidRound)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        if (existing.contains(currentRound)) return;

        entries.add(new ScheduleEntryResponse(
                currentRound,
                item.getBidStartDt(),
                item.getBidEndDt(),
                null,
                item.getStatus().name(),
                null,
                item.getMinBidPrice(),
                null
        ));
    }

    /**
     * 회차별 최저입찰가 합성: appraisalPrice × lowstBidRatio / 100.
     * 둘 중 하나라도 없으면 null.
     */
    private static Long deriveMinBidPrice(BidHistory h, Long appraisalPrice) {
        if (appraisalPrice == null || h.getLowstBidRatio() == null) return null;
        if (h.getLowstBidRatio().signum() <= 0) return null;
        return BigDecimal.valueOf(appraisalPrice)
                .multiply(h.getLowstBidRatio())
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}
