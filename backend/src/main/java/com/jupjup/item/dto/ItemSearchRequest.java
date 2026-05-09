package com.jupjup.item.dto;

import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.domain.SortOption;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 공매 목록 검색 요청 파라미터.
 * @Valid 로 Bean Validation 을 적용하고, 비즈니스 규칙 검증은 서비스 레이어에서 처리한다.
 */
@Getter
@Setter
public class ItemSearchRequest {

    @Size(max = 50, message = "sido는 최대 50자입니다.")
    private String sido;

    @Size(max = 50, message = "sigungu는 최대 50자입니다.")
    private String sigungu;

    @Min(value = 0, message = "minPrice는 0 이상이어야 합니다.")
    private Long minPrice = 100_000_000L;

    @Min(value = 0, message = "maxPrice는 0 이상이어야 합니다.")
    private Long maxPrice = 1_000_000_000L;

    @Min(value = 0, message = "failCount는 0 이상이어야 합니다.")
    private Integer failCount;

    /**
     * 상태 필터. null 이면 노출 가능한 모든 상태(ACTIVE + FAILED).
     * 단일 enum 만 허용 — 보통 "ACTIVE" 로 진행중 매물만 좁히는 용도.
     */
    private ItemStatus status;

    private SortOption sort = SortOption.BID_END_ASC;

    @Min(value = 1, message = "page는 1 이상이어야 합니다.")
    private int page = 1;

    @Min(value = 1, message = "size는 1 이상이어야 합니다.")
    @Max(value = 100, message = "size는 100 이하여야 합니다.")
    private int size = 20;
}
