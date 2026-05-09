package com.jupjup.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Caffeine 캐시 설정.
 *
 * <p>캐시 이름 상수는 이 파일에서 관리한다.
 * 새 캐시를 추가할 때는 반드시 여기에 등록하고 TTL/크기를 명시한다.</p>
 *
 * <ul>
 *   <li>{@code regions}      — 시도/시군구 코드, TTL 24h (변경 빈도 매우 낮음)</li>
 *   <li>{@code items}        — 물건 목록, TTL 5분, max 200</li>
 *   <li>{@code itemDetail}   — 물건 상세 단건, TTL 10분, max 500</li>
 *   <li>{@code bidRateStats} — 지역별 낙찰가율 통계, TTL 1h, max 50 (스케줄러 일 1회 갱신)</li>
 * </ul>
 */
@Configuration
public class CacheConfig {

    /** 지역 코드 캐시 이름 상수 */
    public static final String CACHE_REGIONS = "regions";

    /** 물건 목록 캐시 이름 상수 */
    public static final String CACHE_ITEMS = "items";

    /** 물건 상세 단건 캐시 이름 상수 */
    public static final String CACHE_ITEM_DETAIL = "itemDetail";

    /** 낙찰가율 통계 캐시 이름 상수 */
    public static final String CACHE_BID_RATE_STATS = "bidRateStats";

    @Bean
    public CacheManager cacheManager() {
        CaffeineCache regionsCache = new CaffeineCache(
                CACHE_REGIONS,
                Caffeine.newBuilder()
                        .maximumSize(1)        // 전체 시도/시군구는 단일 키
                        .expireAfterWrite(24, TimeUnit.HOURS)
                        .recordStats()
                        .build()
        );

        CaffeineCache itemsCache = new CaffeineCache(
                CACHE_ITEMS,
                Caffeine.newBuilder()
                        .maximumSize(200)
                        .expireAfterWrite(5, TimeUnit.MINUTES)
                        .recordStats()
                        .build()
        );

        CaffeineCache itemDetailCache = new CaffeineCache(
                CACHE_ITEM_DETAIL,
                Caffeine.newBuilder()
                        .maximumSize(500)
                        .expireAfterWrite(10, TimeUnit.MINUTES)
                        .recordStats()
                        .build()
        );

        CaffeineCache bidRateStatsCache = new CaffeineCache(
                CACHE_BID_RATE_STATS,
                Caffeine.newBuilder()
                        .maximumSize(50)       // sido × period × price-bucket 조합
                        .expireAfterWrite(1, TimeUnit.HOURS)
                        .recordStats()
                        .build()
        );

        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(regionsCache, itemsCache, itemDetailCache, bidRateStatsCache));
        return manager;
    }
}
