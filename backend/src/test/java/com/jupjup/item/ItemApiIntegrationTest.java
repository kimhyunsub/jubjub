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
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * GET /api/v1/items 통합 테스트.
 * Testcontainers PostgreSQL 을 사용하여 실제 DB 환경에서 검증한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Transactional
class ItemApiIntegrationTest {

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

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ItemRepository itemRepository;

    @BeforeEach
    void setUp() throws Exception {
        itemRepository.deleteAll();
        saveItem("THNG001", "서울시 강남구 아파트", "서울특별시", "강남구", "역삼동", 150_000_000L, 0, ItemStatus.ACTIVE);
        saveItem("THNG002", "서울시 서초구 아파트", "서울특별시", "서초구", "방배동", 200_000_000L, 1, ItemStatus.FAILED);
        saveItem("THNG003", "경기도 수원시 아파트", "경기도", "수원시 팔달구", "인계동", 120_000_000L, 0, ItemStatus.ACTIVE);
        saveItem("THNG004", "낙찰 완료 물건 (목록 미노출)", "서울특별시", "마포구", "합정동", 180_000_000L, 0, ItemStatus.SOLD);
    }

    @Test
    @DisplayName("기본 파라미터로 목록 조회 시 ACTIVE/FAILED 물건만 반환")
    void getItems_defaultParams_returnsActiveAndFailed() throws Exception {
        mockMvc.perform(get("/api/v1/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.page.totalCount").value(3))
                .andExpect(jsonPath("$.data.page.currentPage").value(1));
    }

    @Test
    @DisplayName("sido 필터 적용 시 해당 시도 물건만 반환")
    void getItems_withSidoFilter_returnsSidoItems() throws Exception {
        mockMvc.perform(get("/api/v1/items").param("sido", "서울특별시"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(2));
    }

    @Test
    @DisplayName("가격 필터 적용 시 범위 내 물건만 반환")
    void getItems_withPriceFilter_returnsPriceRangeItems() throws Exception {
        mockMvc.perform(get("/api/v1/items")
                        .param("minPrice", "130000000")
                        .param("maxPrice", "210000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(2));
    }

    @Test
    @DisplayName("검색 결과 없으면 200 OK + items 빈 배열 반환")
    void getItems_noResults_returns200WithEmptyList() throws Exception {
        mockMvc.perform(get("/api/v1/items")
                        .param("sido", "제주특별자치도"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isEmpty())
                .andExpect(jsonPath("$.data.page.totalCount").value(0));
    }

    @Test
    @DisplayName("sigungu 단독 사용 시 400 반환")
    void getItems_sigunguWithoutSido_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/items").param("sigungu", "강남구"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("시도(sido) 없이 시군구(sigungu)만 단독으로 사용할 수 없습니다."));
    }

    @Test
    @DisplayName("size=101 요청 시 400 반환")
    void getItems_sizeOver100_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/items").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("minPrice >= maxPrice 시 400 반환")
    void getItems_minPriceGeMaxPrice_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/items")
                        .param("minPrice", "200000000")
                        .param("maxPrice", "150000000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("minPrice는 maxPrice보다 작아야 합니다."));
    }

    @Test
    @DisplayName("허용되지 않은 sort 값 요청 시 400 반환")
    void getItems_invalidSort_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/items").param("sort", "INVALID_SORT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    // ----------------------------------------------------------------
    // Test helper
    // ----------------------------------------------------------------

    private void saveItem(String thngNo, String itemName, String sido, String sigungu,
                          String eupMyunDong, Long appraisalPrice, int failCount,
                          ItemStatus status) throws Exception {
        Item item = createItem(thngNo, itemName, sido, sigungu, eupMyunDong, appraisalPrice, failCount, status);
        itemRepository.save(item);
    }

    /**
     * Item 은 @NoArgsConstructor(access = PROTECTED) 이므로 리플렉션으로 생성.
     * 프로덕션 코드에서는 스케줄러가 생성하므로 테스트 전용.
     */
    private Item createItem(String thngNo, String itemName, String sido, String sigungu,
                            String eupMyunDong, Long appraisalPrice, int failCount,
                            ItemStatus status) throws Exception {
        Item item = createItemViaReflection();
        setField(item, "thngNo", thngNo);
        setField(item, "itemName", itemName);
        setField(item, "sido", sido);
        setField(item, "sigungu", sigungu);
        setField(item, "eupMyunDong", eupMyunDong);
        setField(item, "itemAddress", sido + " " + sigungu + " " + eupMyunDong);
        setField(item, "appraisalPrice", appraisalPrice);
        setField(item, "minBidPrice", (long) (appraisalPrice * 0.8));
        setField(item, "reductionRate", BigDecimal.valueOf(80));
        setField(item, "failCount", failCount);
        setField(item, "status", status);
        setField(item, "cachedAt", Instant.now());
        setField(item, "createdAt", Instant.now());
        setField(item, "updatedAt", Instant.now());
        setField(item, "bidStartDt", Instant.now());
        setField(item, "bidEndDt", Instant.now().plus(7, ChronoUnit.DAYS));
        return item;
    }

    private Item createItemViaReflection() throws Exception {
        // protected 생성자 접근
        var constructor = Item.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
