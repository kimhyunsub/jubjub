package com.jupjup.bid;

import com.jupjup.bid.domain.BidHistory;
import com.jupjup.bid.repository.BidHistoryRepository;
import com.jupjup.config.CacheConfig;
import com.jupjup.item.domain.Item;
import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.repository.ItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET /api/v1/stats/bid-rate 통합 테스트.
 *
 * <p>검증 시나리오:
 * <ol>
 *   <li>sido 미지정 → 시도 단위 집계, count desc 정렬</li>
 *   <li>sido 지정 → 해당 시도의 시군구 단위 집계</li>
 *   <li>period 필터: 컷오프 이전 row 는 제외</li>
 *   <li>유찰/취소 row 는 집계에 포함되지 않음 (낙찰만)</li>
 *   <li>minPrice / maxPrice 가격 범위 필터</li>
 * </ol>
 * </p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class BidStatsApiIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("jupjup_test")
            .withUsername("jupjup")
            .withPassword("jupjup1234");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired MockMvc mockMvc;
    @Autowired ItemRepository itemRepository;
    @Autowired BidHistoryRepository bidHistoryRepository;
    @Autowired CacheManager cacheManager;

    @BeforeEach
    void setUp() throws Exception {
        bidHistoryRepository.deleteAll();
        itemRepository.deleteAll();
        var cache = cacheManager.getCache(CacheConfig.CACHE_BID_RATE_STATS);
        if (cache != null) cache.clear();
    }

    @Test
    @DisplayName("sido 미지정 — 시도 단위 집계, count desc 정렬, 낙찰만 포함")
    void getBidRateStats_groupBySido_returnsAggregatedRowsSorted() throws Exception {
        // 서울 2건 (낙찰), 경기 1건 (낙찰), 인천 1건 (유찰 — 제외)
        seedItem("S-001", "서울특별시", "강남구", 250_000_000L);
        seedItem("S-002", "서울특별시", "강남구", 200_000_000L);
        seedItem("G-001", "경기도",     "수원시", 180_000_000L);
        seedItem("I-001", "인천광역시", "남동구", 150_000_000L);

        Instant recent = Instant.now().minus(10, ChronoUnit.DAYS);
        seedBid("S-001", 1L, 1, "낙찰", new BigDecimal("90.00"), 225_000_000L, recent);
        seedBid("S-002", 2L, 1, "낙찰", new BigDecimal("80.00"), 160_000_000L, recent);
        seedBid("G-001", 3L, 1, "낙찰", new BigDecimal("70.00"), 126_000_000L, recent);
        seedBid("I-001", 4L, 1, "유찰", null,                    null,         recent);

        mockMvc.perform(get("/api/v1/stats/bid-rate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.groupBy").value("sido"))
                .andExpect(jsonPath("$.data.period").value("DAYS_90"))
                .andExpect(jsonPath("$.data.rows.length()").value(2))
                .andExpect(jsonPath("$.data.rows[0].region").value("서울특별시"))
                .andExpect(jsonPath("$.data.rows[0].count").value(2))
                .andExpect(jsonPath("$.data.rows[0].avgBidRate").value(85.00))
                .andExpect(jsonPath("$.data.rows[1].region").value("경기도"))
                .andExpect(jsonPath("$.data.rows[1].count").value(1));
    }

    @Test
    @DisplayName("sido 지정 — 시군구 단위 집계")
    void getBidRateStats_groupBySigungu_filteredBySido() throws Exception {
        seedItem("S-101", "서울특별시", "강남구", 250_000_000L);
        seedItem("S-102", "서울특별시", "서초구", 280_000_000L);
        seedItem("G-101", "경기도",     "수원시", 180_000_000L);

        Instant recent = Instant.now().minus(5, ChronoUnit.DAYS);
        seedBid("S-101", 1L, 1, "낙찰", new BigDecimal("88.00"), 220_000_000L, recent);
        seedBid("S-102", 2L, 1, "낙찰", new BigDecimal("92.00"), 257_600_000L, recent);
        seedBid("G-101", 3L, 1, "낙찰", new BigDecimal("70.00"), 126_000_000L, recent);

        mockMvc.perform(get("/api/v1/stats/bid-rate").param("sido", "서울특별시"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.groupBy").value("sigungu"))
                .andExpect(jsonPath("$.data.rows.length()").value(2))
                .andExpect(jsonPath("$.data.rows[*].region").value(
                        org.hamcrest.Matchers.containsInAnyOrder("강남구", "서초구")));
    }

    @Test
    @DisplayName("period 컷오프 이전 row 는 집계 제외")
    void getBidRateStats_periodFilter_excludesOldRows() throws Exception {
        seedItem("OLD-001", "서울특별시", "강남구", 200_000_000L);

        Instant tooOld = Instant.now().minus(120, ChronoUnit.DAYS); // DAYS_90 컷오프 밖
        seedBid("OLD-001", 1L, 1, "낙찰", new BigDecimal("80.00"), 160_000_000L, tooOld);

        mockMvc.perform(get("/api/v1/stats/bid-rate").param("period", "DAYS_90"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows.length()").value(0));

        mockMvc.perform(get("/api/v1/stats/bid-rate").param("period", "YEAR_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows.length()").value(1));
    }

    @Test
    @DisplayName("minPrice / maxPrice 가격 범위 필터")
    void getBidRateStats_priceRange_appliedToAppraisalPrice() throws Exception {
        seedItem("P-LOW",  "서울특별시", "강남구", 80_000_000L);   // 1억 미만
        seedItem("P-MID",  "서울특별시", "서초구", 200_000_000L);  // 1~3억
        seedItem("P-HIGH", "서울특별시", "송파구", 500_000_000L);  // 3억 초과

        Instant recent = Instant.now().minus(5, ChronoUnit.DAYS);
        seedBid("P-LOW",  1L, 1, "낙찰", new BigDecimal("70.00"), 56_000_000L,  recent);
        seedBid("P-MID",  2L, 1, "낙찰", new BigDecimal("85.00"), 170_000_000L, recent);
        seedBid("P-HIGH", 3L, 1, "낙찰", new BigDecimal("95.00"), 475_000_000L, recent);

        mockMvc.perform(get("/api/v1/stats/bid-rate")
                        .param("sido",     "서울특별시")
                        .param("minPrice", "100000000")
                        .param("maxPrice", "300000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows.length()").value(1))
                .andExpect(jsonPath("$.data.rows[0].region").value("서초구"))
                .andExpect(jsonPath("$.data.rows[0].count").value(1));
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private void seedItem(String thngNo, String sido, String sigungu, long appraisal) throws Exception {
        var ctor = Item.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        Item item = ctor.newInstance();
        setField(item, "thngNo",         thngNo);
        setField(item, "itemName",       "테스트 " + thngNo);
        setField(item, "sido",           sido);
        setField(item, "sigungu",        sigungu);
        setField(item, "appraisalPrice", appraisal);
        setField(item, "minBidPrice",    appraisal * 80 / 100);
        setField(item, "reductionRate",  BigDecimal.valueOf(80));
        setField(item, "failCount",      0);
        setField(item, "status",         ItemStatus.SOLD);
        setField(item, "detailCollected", false);
        Instant now = Instant.now();
        setField(item, "cachedAt",       now);
        setField(item, "createdAt",      now);
        setField(item, "updatedAt",      now);
        setField(item, "bidStartDt",     now.minus(7, ChronoUnit.DAYS));
        setField(item, "bidEndDt",       now);
        itemRepository.save(item);
    }

    private void seedBid(String thngNo, long pbctNo, int round, String result,
                         BigDecimal bidRate, Long winningPrice, Instant bidDate) throws Exception {
        var ctor = BidHistory.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        BidHistory h = ctor.newInstance();
        setField(h, "thngNo",        thngNo);
        setField(h, "pbctNo",        pbctNo);
        setField(h, "bidRound",      round);
        setField(h, "bidResult",     result);
        setField(h, "bidRate",       bidRate);
        setField(h, "winningPrice",  winningPrice);
        setField(h, "bidDate",       bidDate);
        Instant now = Instant.now();
        setField(h, "collectedAt",   now);
        setField(h, "createdAt",     now);
        setField(h, "updatedAt",     now);
        bidHistoryRepository.save(h);
    }

    private void setField(Object target, String name, Object value) throws Exception {
        Class<?> clazz = target.getClass();
        while (clazz != null) {
            try {
                Field f = clazz.getDeclaredField(name);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name + " in " + target.getClass());
    }
}
