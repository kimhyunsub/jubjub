package com.jupjup.item;

import com.jupjup.item.domain.Item;
import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.repository.ItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
 * 큐레이션 목록 통합 테스트 — {@code /items/new}, {@code /items/closing-soon},
 * {@code /items/half-price}.
 *
 * <p>각 큐레이션의 컷오프 조건이 정확히 적용되는지, 그리고 기본 가격 필터(1~3억)와
 * 결합했을 때 기대대로 동작하는지 검증한다.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class ItemCurationApiIntegrationTest {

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

    @Autowired MockMvc        mockMvc;
    @Autowired ItemRepository itemRepository;

    @BeforeEach
    void setUp() {
        itemRepository.deleteAll();
    }

    @Test
    @DisplayName("/items/new — createdAt < 7일 이내 만 포함, createdAt DESC 정렬")
    void getNewItems_returnsOnlyRecentlyCreated_orderByCreatedDesc() throws Exception {
        Instant now = Instant.now();
        seedItem("NEW-FRESH",  150_000_000L, BigDecimal.valueOf(80),
                now.minus(1, ChronoUnit.DAYS),  now.plus(10, ChronoUnit.DAYS), 0, ItemStatus.ACTIVE);
        seedItem("NEW-MID",    200_000_000L, BigDecimal.valueOf(80),
                now.minus(3, ChronoUnit.DAYS),  now.plus(10, ChronoUnit.DAYS), 0, ItemStatus.ACTIVE);
        seedItem("NEW-OLD",    180_000_000L, BigDecimal.valueOf(80),
                now.minus(30, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS), 0, ItemStatus.ACTIVE);

        mockMvc.perform(get("/api/v1/items/new"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.page.totalCount").value(2))
                .andExpect(jsonPath("$.data.items[0].thngNo").value("NEW-FRESH"))
                .andExpect(jsonPath("$.data.items[1].thngNo").value("NEW-MID"));
    }

    @Test
    @DisplayName("/items/closing-soon — bidEndDt ∈ [now, now+7d), bidEndDt ASC 정렬")
    void getClosingSoonItems_returnsItemsClosingWithinWindow_orderByEndAsc() throws Exception {
        Instant now = Instant.now();
        seedItem("CS-TODAY",   150_000_000L, BigDecimal.valueOf(80),
                now.minus(2, ChronoUnit.DAYS), now.plus(1, ChronoUnit.HOURS), 0, ItemStatus.ACTIVE);
        seedItem("CS-3DAYS",   200_000_000L, BigDecimal.valueOf(80),
                now.minus(2, ChronoUnit.DAYS), now.plus(3, ChronoUnit.DAYS),  0, ItemStatus.ACTIVE);
        seedItem("CS-FAR",     180_000_000L, BigDecimal.valueOf(80),
                now.minus(2, ChronoUnit.DAYS), now.plus(20, ChronoUnit.DAYS), 0, ItemStatus.ACTIVE);
        seedItem("CS-PAST",    170_000_000L, BigDecimal.valueOf(80),
                now.minus(20, ChronoUnit.DAYS), now.minus(1, ChronoUnit.HOURS), 0, ItemStatus.ACTIVE);

        mockMvc.perform(get("/api/v1/items/closing-soon"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(2))
                .andExpect(jsonPath("$.data.items[0].thngNo").value("CS-TODAY"))
                .andExpect(jsonPath("$.data.items[1].thngNo").value("CS-3DAYS"));
    }

    @Test
    @DisplayName("/items/half-price — reductionRate ≤ 50, reductionRate ASC 정렬")
    void getHalfPriceItems_returnsHeavilyDiscounted_orderByReductionAsc() throws Exception {
        Instant now = Instant.now();
        seedItem("HP-30",  150_000_000L, BigDecimal.valueOf(30),
                now.minus(2, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS), 3, ItemStatus.FAILED);
        seedItem("HP-50",  200_000_000L, BigDecimal.valueOf(50),
                now.minus(2, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS), 2, ItemStatus.FAILED);
        seedItem("HP-70",  180_000_000L, BigDecimal.valueOf(70),
                now.minus(2, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS), 1, ItemStatus.FAILED);
        seedItem("HP-90",  170_000_000L, BigDecimal.valueOf(90),
                now.minus(2, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS), 0, ItemStatus.ACTIVE);

        mockMvc.perform(get("/api/v1/items/half-price"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(2))
                .andExpect(jsonPath("$.data.items[0].thngNo").value("HP-30"))
                .andExpect(jsonPath("$.data.items[1].thngNo").value("HP-50"));
    }

    @Test
    @DisplayName("큐레이션도 SOLD/CANCELLED 는 노출하지 않는다")
    void curation_excludesSoldAndCancelled() throws Exception {
        Instant now = Instant.now();
        seedItem("CUR-SOLD", 150_000_000L, BigDecimal.valueOf(40),
                now.minus(1, ChronoUnit.DAYS), now.plus(2, ChronoUnit.DAYS), 0, ItemStatus.SOLD);

        mockMvc.perform(get("/api/v1/items/new"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(0));
        mockMvc.perform(get("/api/v1/items/closing-soon"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(0));
        mockMvc.perform(get("/api/v1/items/half-price"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(0));
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private void seedItem(String thngNo, long appraisal, BigDecimal reductionRate,
                          Instant createdAt, Instant bidEndDt, int failCount, ItemStatus status) {
        try {
            var ctor = Item.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            Item item = ctor.newInstance();
            setField(item, "thngNo",          thngNo);
            setField(item, "itemName",        "테스트 " + thngNo);
            setField(item, "sido",            "서울특별시");
            setField(item, "sigungu",         "강남구");
            setField(item, "eupMyunDong",     "역삼동");
            setField(item, "itemAddress",     "서울특별시 강남구 역삼동");
            setField(item, "appraisalPrice",  appraisal);
            setField(item, "minBidPrice",     appraisal * reductionRate.longValue() / 100);
            setField(item, "reductionRate",   reductionRate);
            setField(item, "failCount",       failCount);
            setField(item, "status",          status);
            setField(item, "detailCollected", false);
            setField(item, "cachedAt",        createdAt);
            setField(item, "createdAt",       createdAt);
            setField(item, "updatedAt",       createdAt);
            setField(item, "bidStartDt",      createdAt);
            setField(item, "bidEndDt",        bidEndDt);
            itemRepository.save(item);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
