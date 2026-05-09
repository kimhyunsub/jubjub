package com.jupjup.bid.service;

import com.jupjup.bid.domain.BidHistory;
import com.jupjup.bid.dto.BidHistoryItemResponse;
import com.jupjup.bid.dto.BidHistoryListResponse;
import com.jupjup.bid.repository.BidHistoryRepository;
import com.jupjup.common.exception.ResourceNotFoundException;
import com.jupjup.item.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 단건 물건의 입찰이력 조회 서비스.
 *
 * <p>{@code GET /api/v1/items/{thngNo}/bid-history} 의 백엔드. 존재하지 않는 thngNo 는 404,
 * 입찰이력이 없는 경우는 빈 리스트로 200 OK.</p>
 */
@Service
@RequiredArgsConstructor
public class BidHistoryService {

    private final BidHistoryRepository bidHistoryRepository;
    private final ItemRepository       itemRepository;

    @Transactional(readOnly = true)
    public BidHistoryListResponse getBidHistory(String thngNo) {
        if (itemRepository.findByThngNo(thngNo).isEmpty()) {
            throw new ResourceNotFoundException("Item", thngNo);
        }

        List<BidHistory> rows = bidHistoryRepository.findByThngNoOrderByBidDateDesc(thngNo);
        List<BidHistoryItemResponse> dtos = rows.stream()
                .map(BidHistoryService::toDto)
                .toList();
        return new BidHistoryListResponse(thngNo, dtos.size(), dtos);
    }

    private static BidHistoryItemResponse toDto(BidHistory h) {
        return new BidHistoryItemResponse(
                h.getBidRound(),
                h.getBidDate(),
                h.getBidResult(),
                h.getBidCount(),
                h.getInvalidBidCount(),
                h.getAppraisalPrice(),
                h.getWinningPrice(),
                h.getBidRate(),
                h.getLowstBidRatio()
        );
    }
}
