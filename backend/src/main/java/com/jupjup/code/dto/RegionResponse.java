package com.jupjup.code.dto;

import java.util.List;

/**
 * 시도/시군구 목록 응답 DTO.
 */
public record RegionResponse(
        List<SidoGroup> regions
) {

    public record SidoGroup(
            String sido,
            List<String> sigungus
    ) {
    }
}
