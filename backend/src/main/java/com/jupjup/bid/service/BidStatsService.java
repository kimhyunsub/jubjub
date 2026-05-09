package com.jupjup.bid.service;

import com.jupjup.bid.dto.BidRateStatsPeriod;
import com.jupjup.bid.dto.BidRateStatsRequest;
import com.jupjup.bid.dto.BidRateStatsResponse;
import com.jupjup.bid.dto.BidRateStatsRow;
import com.jupjup.bid.repository.BidHistoryRepository;
import com.jupjup.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 낙찰가율 통계 서비스.
 *
 * <p>{@link BidHistoryRepository} 가 group by 집계를 수행하고, 본 서비스는 요청 파라미터
 * 정규화 + 시도/시군구 분기 + 캐싱 만 담당한다.</p>
 *
 * <p>캐시: {@value CacheConfig#CACHE_BID_RATE_STATS} (TTL 1h). 입찰결과 수집 스케줄러는
 * 일 1회 (10:00 KST) 만 돌아가므로 1시간 TTL 로도 일중 일관성은 충분.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BidStatsService {

    static final String GROUP_BY_SIDO    = "sido";
    static final String GROUP_BY_SIGUNGU = "sigungu";

    private final BidHistoryRepository bidHistoryRepository;

    /**
     * 낙찰가율 통계 조회.
     * <ul>
     *   <li>{@code request.sido} 미지정 → 전국 시도 단위 집계</li>
     *   <li>{@code request.sido} 지정   → 해당 시도 내 시군구 단위 집계</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    @Cacheable(
            cacheNames = CacheConfig.CACHE_BID_RATE_STATS,
            key = "T(java.util.Objects).hash(#request.sido, #request.period, #request.minPrice, #request.maxPrice)"
    )
    public BidRateStatsResponse getBidRateStats(BidRateStatsRequest request) {
        BidRateStatsPeriod period = request.getPeriod() != null
                ? request.getPeriod()
                : BidRateStatsPeriod.DAYS_90;
        Instant since = Instant.now().minus(period.days(), ChronoUnit.DAYS);

        boolean sigunguMode = request.getSido() != null && !request.getSido().isBlank();
        String groupBy = sigunguMode ? GROUP_BY_SIGUNGU : GROUP_BY_SIDO;

        List<BidRateStatsRow> rows = sigunguMode
                ? bidHistoryRepository.aggregateBidRateBySigungu(
                        request.getSido(), since, request.getMinPrice(), request.getMaxPrice())
                : bidHistoryRepository.aggregateBidRateBySido(
                        since, request.getMinPrice(), request.getMaxPrice());

        log.debug("낙찰가율 통계: groupBy={}, period={}, rows={}", groupBy, period, rows.size());
        return new BidRateStatsResponse(groupBy, period, rows);
    }
}
