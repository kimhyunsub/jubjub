package com.jupjup.item.service;

import com.jupjup.common.exception.ResourceNotFoundException;
import com.jupjup.item.domain.Item;
import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.dto.ItemDetailResponse;
import com.jupjup.item.mapper.ItemMapper;
import com.jupjup.item.repository.ItemRepository;
import com.jupjup.item.service.ItemService.ItemDetailServiceResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 물건 상세 DB 조회 + DTO 변환 담당 빈.
 *
 * <p>{@link ItemService#getItemDetail(String)} 에서 {@code @Cacheable} 만 담당하고,
 * 실제 DB 조회는 이 빈을 통해 수행한다. 이를 통해
 * {@code @Cacheable} 과 {@code @Transactional(readOnly=true)} 프록시가
 * 각각의 빈에서 독립적으로 적용된다.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ItemDetailReader {

    private static final String MSG_COLLECTING = "상세 정보를 수집 중입니다. 잠시 후 다시 확인해주세요.";
    private static final String MSG_SOLD       = "낙찰 완료된 물건입니다.";
    private static final String MSG_CANCELLED  = "취소/취하된 물건입니다.";
    private static final String MSG_EXPIRED    = "입찰 마감된 물건입니다. 곧 결과가 반영됩니다.";

    private final ItemRepository itemRepository;
    private final ItemMapper     itemMapper;

    /**
     * DB에서 물건 상세를 조회하고 서비스 결과 레코드를 반환한다.
     *
     * <p>트랜잭션이 이 메서드에만 걸리므로 캐시 히트 시 트랜잭션이 시작되지 않는다.</p>
     *
     * @param thngNo 물건번호
     * @return {@link ItemDetailServiceResult}
     * @throws ResourceNotFoundException 미존재 thngNo
     */
    @Transactional(readOnly = true)
    public ItemDetailServiceResult read(String thngNo) {
        Item item = itemRepository.findByThngNo(thngNo)
                .orElseThrow(() -> new ResourceNotFoundException("물건을 찾을 수 없습니다."));

        ItemDetailResponse dto = itemMapper.toDetailResponse(item);
        boolean isPartial = !Boolean.TRUE.equals(item.getDetailCollected());

        String message = isPartial
                ? MSG_COLLECTING
                : resolveStatusMessage(item.getStatus());

        log.debug("Item detail DB read: thngNo={}, status={}, isPartial={}",
                thngNo, item.getStatus(), isPartial);

        return new ItemDetailServiceResult(dto, message, isPartial);
    }

    private String resolveStatusMessage(ItemStatus status) {
        return switch (status) {
            case SOLD      -> MSG_SOLD;
            case CANCELLED -> MSG_CANCELLED;
            case EXPIRED   -> MSG_EXPIRED;
            default        -> null;
        };
    }
}
