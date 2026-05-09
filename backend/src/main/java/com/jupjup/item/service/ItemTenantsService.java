package com.jupjup.item.service;

import com.jupjup.common.exception.ResourceNotFoundException;
import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.item.domain.Item;
import com.jupjup.item.dto.TenantItemResponse;
import com.jupjup.item.dto.TenantsResponse;
import com.jupjup.item.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * 임대차정보 조회 서비스 — {@code GET /api/v1/items/{thngNo}/tenants}.
 *
 * <p>데이터 source: {@link Item#getDetailJson()} 의 {@code leasInfList}.
 * detail 미수집 상태에서는 빈 리스트 + {@code dataComplete=false}.</p>
 */
@Service
@RequiredArgsConstructor
public class ItemTenantsService {

    private final ItemRepository itemRepository;

    @Transactional(readOnly = true)
    public TenantsResponse getTenants(String thngNo) {
        Item item = itemRepository.findByThngNo(thngNo)
                .orElseThrow(() -> new ResourceNotFoundException("Item", thngNo));

        boolean complete = Boolean.TRUE.equals(item.getDetailCollected());
        OnbidItemDetailRaw detail = item.getDetailJson();
        if (detail == null || detail.getLeasInfList() == null) {
            return new TenantsResponse(thngNo, 0, complete, Collections.emptyList());
        }

        List<TenantItemResponse> items = detail.getLeasInfList().stream()
                .map(ItemTenantsService::toDto)
                .toList();
        return new TenantsResponse(thngNo, items.size(), complete, items);
    }

    private static TenantItemResponse toDto(OnbidItemDetailRaw.LeasInf l) {
        return new TenantItemResponse(
                l.getIrstDivNm(),
                l.getCltrInprNm(),
                l.getBidGrteeAmt(),
                l.getMthrAmt(),
                l.getConvGrteeAmt(),
                l.getCfmtnYmd(),
                l.getMvinYmd()
        );
    }
}
