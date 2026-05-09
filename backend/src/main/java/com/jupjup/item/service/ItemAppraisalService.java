package com.jupjup.item.service;

import com.jupjup.common.exception.ResourceNotFoundException;
import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.item.domain.Item;
import com.jupjup.item.dto.AppraisalItemResponse;
import com.jupjup.item.dto.AppraisalResponse;
import com.jupjup.item.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * 감정평가 이력 조회 서비스 — {@code GET /api/v1/items/{thngNo}/appraisal}.
 *
 * <p>데이터 source: {@link Item#getDetailJson()} 의 {@code apslEvlClgList}.
 * detail 미수집 상태에서는 빈 리스트 + {@code dataComplete=false}.</p>
 */
@Service
@RequiredArgsConstructor
public class ItemAppraisalService {

    private final ItemRepository itemRepository;

    @Transactional(readOnly = true)
    public AppraisalResponse getAppraisal(String thngNo) {
        Item item = itemRepository.findByThngNo(thngNo)
                .orElseThrow(() -> new ResourceNotFoundException("Item", thngNo));

        boolean complete = Boolean.TRUE.equals(item.getDetailCollected());
        OnbidItemDetailRaw detail = item.getDetailJson();
        if (detail == null || detail.getApslEvlClgList() == null) {
            return new AppraisalResponse(thngNo, 0, complete, Collections.emptyList());
        }

        List<AppraisalItemResponse> items = detail.getApslEvlClgList().stream()
                .map(ItemAppraisalService::toDto)
                .toList();
        return new AppraisalResponse(thngNo, items.size(), complete, items);
    }

    private static AppraisalItemResponse toDto(OnbidItemDetailRaw.ApslEvlClg a) {
        return new AppraisalItemResponse(
                a.getApslEvlOrgNm(),
                a.getApslApprNm(),
                a.getApslEvlYmd(),
                a.getApslEvlAmt(),
                a.getUrlAdr()
        );
    }
}
