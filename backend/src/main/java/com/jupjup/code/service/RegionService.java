package com.jupjup.code.service;

import com.jupjup.code.dto.RegionResponse;
import com.jupjup.code.repository.RegionQueryRepository;
import com.jupjup.item.domain.QItem;
import com.querydsl.core.Tuple;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.jupjup.config.CacheConfig.CACHE_REGIONS;

/**
 * 시도/시군구 지역 코드 서비스.
 * 24h Caffeine 캐시 적용 (TTL 은 CacheConfig 에서 관리).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegionService {

    private final RegionQueryRepository regionQueryRepository;
    private static final QItem item = QItem.item;

    /**
     * 지역 코드 목록 조회.
     * ACTIVE/FAILED 물건에서 사용 중인 시도/시군구를 집계하여 반환한다.
     *
     * <p>캐시: {@code regions} — TTL 24h (CacheConfig 에서 설정)</p>
     */
    @Cacheable(CACHE_REGIONS)
    @Transactional(readOnly = true)
    public RegionResponse getRegions() {
        List<Tuple> tuples = regionQueryRepository.findDistinctSidoSigungu();

        // sido → List<sigungu> 로 그룹화. sigungu null 인 sido(세종 등)도 빈 리스트로 등록해
        // dropdown 에 노출되도록 한다.
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (Tuple t : tuples) {
            String sido = t.get(item.sido);
            String sigungu = t.get(item.sigungu);
            if (sido == null) continue;
            List<String> bucket = grouped.computeIfAbsent(sido, k -> new ArrayList<>());
            if (sigungu != null) {
                bucket.add(sigungu);
            }
        }

        List<RegionResponse.SidoGroup> sidoGroups = grouped.entrySet().stream()
                .map(e -> new RegionResponse.SidoGroup(e.getKey(), e.getValue()))
                .toList();

        log.debug("Regions loaded: {} sido(s)", sidoGroups.size());
        return new RegionResponse(sidoGroups);
    }
}
