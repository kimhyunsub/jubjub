package com.jupjup.item.dto;

import java.time.Instant;

/**
 * 공매 일정 한 회차 항목.
 *
 * <ul>
 *   <li>이미 개찰된 회차 — {@link com.jupjup.bid.domain.BidHistory} 기반.
 *       {@code bidStartDt} / {@code bidEndDt} 는 보유 데이터가 없어 null.</li>
 *   <li>현재 진행 중 회차 — {@link com.jupjup.item.domain.Item#getBidStartDt()},
 *       {@link com.jupjup.item.domain.Item#getBidEndDt()} 기반. {@code openDt} 는 null.</li>
 * </ul>
 *
 * @param minBidPrice 회차별 최저입찰가 — bid_history.lowstBidRatio × Item.appraisalPrice 로 합성. 없으면 null.
 * @param bidders     유효 입찰자 수 — bid_history.bidCount. 없으면 null.
 */
public record ScheduleEntryResponse(
        Integer round,
        Instant bidStartDt,
        Instant bidEndDt,
        Instant openDt,
        String status,
        Long winningPrice,
        Long minBidPrice,
        Integer bidders
) {
}
