package com.jupjup.item.service;

import com.jupjup.common.exception.ResourceNotFoundException;
import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.item.domain.Item;
import com.jupjup.item.dto.RightsItemResponse;
import com.jupjup.item.dto.RightsResponse;
import com.jupjup.item.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * 등기권리 조회 서비스 — {@code GET /api/v1/items/{thngNo}/rights}.
 *
 * <p>데이터 source: {@link Item#getDetailJson()} 의 {@code rgstPrmrInfList}.
 * detail 미수집 상태에서는 빈 리스트 + {@code dataComplete=false} 로 응답한다.</p>
 */
@Service
@RequiredArgsConstructor
public class ItemRightsService {

    private final ItemRepository itemRepository;

    @Transactional(readOnly = true)
    public RightsResponse getRights(String thngNo) {
        Item item = itemRepository.findByThngNo(thngNo)
                .orElseThrow(() -> new ResourceNotFoundException("Item", thngNo));

        OnbidItemDetailRaw detail = item.getDetailJson();
        if (detail == null || detail.getRgstPrmrInfList() == null) {
            return new RightsResponse(thngNo, 0, Boolean.TRUE.equals(item.getDetailCollected()), Collections.emptyList());
        }

        List<RightsItemResponse> items = detail.getRgstPrmrInfList().stream()
                .map(ItemRightsService::toDto)
                .toList();
        return new RightsResponse(thngNo, items.size(), Boolean.TRUE.equals(item.getDetailCollected()), items);
    }

    private static RightsItemResponse toDto(OnbidItemDetailRaw.RgstPrmrInf r) {
        return new RightsItemResponse(
                r.getIrstDivNm(),
                r.getCltrInprNm(),
                r.getInprStngAmt(),
                r.getRgstYmd()
        );
    }
}
