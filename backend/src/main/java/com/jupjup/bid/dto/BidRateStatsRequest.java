package com.jupjup.bid.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 낙찰가율 통계 조회 요청 파라미터.
 *
 * <ul>
 *   <li>{@code sido} 미지정 — 시도 단위 집계 (전국 시도 row 반환)</li>
 *   <li>{@code sido} 지정   — 해당 시도의 시군구 단위 집계</li>
 * </ul>
 *
 * <p>가격 범위는 {@code item.appraisal_price} (감정가) 기준.
 * 줍줍 타겟은 1~3억대지만, 통계는 사용자가 보고 싶은 범위로 자유롭게 좁힐 수 있다.</p>
 */
@Getter
@Setter
public class BidRateStatsRequest {

    @Size(max = 50, message = "sido는 최대 50자입니다.")
    private String sido;

    private BidRateStatsPeriod period = BidRateStatsPeriod.DAYS_90;

    @Min(value = 0, message = "minPrice는 0 이상이어야 합니다.")
    private Long minPrice;

    @Min(value = 0, message = "maxPrice는 0 이상이어야 합니다.")
    private Long maxPrice;
}
