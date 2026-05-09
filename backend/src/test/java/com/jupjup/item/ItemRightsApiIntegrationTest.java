package com.jupjup.item;

import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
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
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET /api/v1/items/{thngNo}/rights 통합 테스트.
 *
 * <p>{@code Item.detailJson} (JSONB) 의 {@code rgstPrmrInfList} 가 정상적으로 직렬화/역직렬화되어
 * 등기권리 응답으로 노출되는지 검증.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class ItemRightsApiIntegrationTest {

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
    @DisplayName("/rights — detailJson 의 등기권리 list 를 응답에 노출")
    void getRights_returnsRgstPrmrInfList() throws Exception {
        OnbidItemDetailRaw.RgstPrmrInf r1 = newRgst("근저당권", "주식회사 KB저축은행", 250_000_000L, "20240115");
        OnbidItemDetailRaw.RgstPrmrInf r2 = newRgst("가압류",   "홍길동",                 80_000_000L,  "20250320");
        OnbidItemDetailRaw raw = newDetailRaw(List.of(r1, r2));

        seedItem("R-001", true, raw);

        mockMvc.perform(get("/api/v1/items/R-001/rights"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.thngNo").value("R-001"))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.dataComplete").value(true))
                .andExpect(jsonPath("$.data.items[0].rightType").value("근저당권"))
                .andExpect(jsonPath("$.data.items[0].rightHolder").value("주식회사 KB저축은행"))
                .andExpect(jsonPath("$.data.items[0].settledAmount").value(250000000))
                .andExpect(jsonPath("$.data.items[0].registeredYmd").value("20240115"))
                .andExpect(jsonPath("$.data.items[1].rightType").value("가압류"));
    }

    @Test
    @DisplayName("/rights — detail 미수집 상태는 빈 리스트 + dataComplete=false")
    void getRights_detailNotCollected_returnsEmpty() throws Exception {
        seedItem("R-NOTYET", false, null);

        mockMvc.perform(get("/api/v1/items/R-NOTYET/rights"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(0))
                .andExpect(jsonPath("$.data.dataComplete").value(false))
                .andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    @DisplayName("/rights — detail 수집되었으나 등기권리 list 가 비어있으면 빈 리스트 + dataComplete=true")
    void getRights_emptyRights_returnsEmptyButComplete() throws Exception {
        OnbidItemDetailRaw raw = newDetailRaw(List.of());
        seedItem("R-EMPTY", true, raw);

        mockMvc.perform(get("/api/v1/items/R-EMPTY/rights"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(0))
                .andExpect(jsonPath("$.data.dataComplete").value(true))
                .andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    @DisplayName("/rights — 미존재 thngNo 는 404")
    void getRights_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/items/NOPE/rights"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private void seedItem(String thngNo, boolean detailCollected, OnbidItemDetailRaw detailJson) throws Exception {
        var ctor = Item.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        Item item = ctor.newInstance();
        setField(item, "thngNo",          thngNo);
        setField(item, "itemName",        "테스트 " + thngNo);
        setField(item, "sido",            "서울특별시");
        setField(item, "sigungu",         "강남구");
        setField(item, "appraisalPrice",  200_000_000L);
        setField(item, "minBidPrice",     160_000_000L);
        setField(item, "reductionRate",   BigDecimal.valueOf(80));
        setField(item, "failCount",       0);
        setField(item, "status",          ItemStatus.ACTIVE);
        setField(item, "detailCollected", detailCollected);
        if (detailJson != null) {
            setField(item, "detailJson", detailJson);
        }
        Instant now = Instant.now();
        setField(item, "cachedAt",  now);
        setField(item, "createdAt", now);
        setField(item, "updatedAt", now);
        itemRepository.save(item);
    }

    private OnbidItemDetailRaw newDetailRaw(List<OnbidItemDetailRaw.RgstPrmrInf> rgstList) throws Exception {
        OnbidItemDetailRaw raw = new OnbidItemDetailRaw();
        setField(raw, "rgstPrmrInfList", rgstList);
        return raw;
    }

    private OnbidItemDetailRaw.RgstPrmrInf newRgst(String type, String holder, Long amount, String ymd) throws Exception {
        OnbidItemDetailRaw.RgstPrmrInf r = new OnbidItemDetailRaw.RgstPrmrInf();
        setField(r, "irstDivNm",   type);
        setField(r, "cltrInprNm",  holder);
        setField(r, "inprStngAmt", amount);
        setField(r, "rgstYmd",     ymd);
        return r;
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
