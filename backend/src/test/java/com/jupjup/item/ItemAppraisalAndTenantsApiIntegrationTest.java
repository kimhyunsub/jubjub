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
 * GET /api/v1/items/{thngNo}/appraisal + /tenants 통합 테스트.
 *
 * <p>{@link Item#getDetailJson()} (JSONB) 의 nested list 가 직렬화/역직렬화를 거쳐
 * 응답에 정확히 노출되는지 검증.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class ItemAppraisalAndTenantsApiIntegrationTest {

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

    // ---- /appraisal -------------------------------------------------

    @Test
    @DisplayName("/appraisal — apslEvlClgList 노출")
    void getAppraisal_returnsList() throws Exception {
        OnbidItemDetailRaw.ApslEvlClg a1 = newAppraisal("한국감정평가법인", "김감정", "20240115", 250_000_000L,
                "https://example.com/eval1.pdf");
        OnbidItemDetailRaw.ApslEvlClg a2 = newAppraisal("나라감정평가법인", "이감정", "20240220", 248_000_000L,
                "https://example.com/eval2.pdf");
        OnbidItemDetailRaw raw = new OnbidItemDetailRaw();
        setField(raw, "apslEvlClgList", List.of(a1, a2));

        seedItem("AP-001", true, raw);

        mockMvc.perform(get("/api/v1/items/AP-001/appraisal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.thngNo").value("AP-001"))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.dataComplete").value(true))
                .andExpect(jsonPath("$.data.items[0].appraiserOrg").value("한국감정평가법인"))
                .andExpect(jsonPath("$.data.items[0].appraiser").value("김감정"))
                .andExpect(jsonPath("$.data.items[0].evaluatedYmd").value("20240115"))
                .andExpect(jsonPath("$.data.items[0].appraisedAmount").value(250000000))
                .andExpect(jsonPath("$.data.items[0].documentUrl").value("https://example.com/eval1.pdf"));
    }

    @Test
    @DisplayName("/appraisal — detail 미수집은 빈 리스트 + dataComplete=false")
    void getAppraisal_notCollected_emptyList() throws Exception {
        seedItem("AP-NOTYET", false, null);

        mockMvc.perform(get("/api/v1/items/AP-NOTYET/appraisal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(0))
                .andExpect(jsonPath("$.data.dataComplete").value(false))
                .andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    @DisplayName("/appraisal — 미존재 thngNo 는 404")
    void getAppraisal_notFound_404() throws Exception {
        mockMvc.perform(get("/api/v1/items/NOPE/appraisal"))
                .andExpect(status().isNotFound());
    }

    // ---- /tenants ---------------------------------------------------

    @Test
    @DisplayName("/tenants — leasInfList 노출")
    void getTenants_returnsList() throws Exception {
        OnbidItemDetailRaw.LeasInf t1 = newTenant("임차인", "박세입", 50_000_000L, 500_000L, 100_000_000L,
                "20230410", "20230401");
        OnbidItemDetailRaw.LeasInf t2 = newTenant("전세권자", "최전세", 200_000_000L, null, 200_000_000L,
                "20240115", "20240110");
        OnbidItemDetailRaw raw = new OnbidItemDetailRaw();
        setField(raw, "leasInfList", List.of(t1, t2));

        seedItem("TN-001", true, raw);

        mockMvc.perform(get("/api/v1/items/TN-001/tenants"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thngNo").value("TN-001"))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.dataComplete").value(true))
                .andExpect(jsonPath("$.data.items[0].rightType").value("임차인"))
                .andExpect(jsonPath("$.data.items[0].tenantName").value("박세입"))
                .andExpect(jsonPath("$.data.items[0].depositAmount").value(50000000))
                .andExpect(jsonPath("$.data.items[0].monthlyRent").value(500000))
                .andExpect(jsonPath("$.data.items[0].convertedDeposit").value(100000000))
                .andExpect(jsonPath("$.data.items[0].confirmedYmd").value("20230410"))
                .andExpect(jsonPath("$.data.items[0].movedInYmd").value("20230401"))
                .andExpect(jsonPath("$.data.items[1].rightType").value("전세권자"));
    }

    @Test
    @DisplayName("/tenants — detail 미수집은 빈 리스트 + dataComplete=false")
    void getTenants_notCollected_emptyList() throws Exception {
        seedItem("TN-NOTYET", false, null);

        mockMvc.perform(get("/api/v1/items/TN-NOTYET/tenants"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(0))
                .andExpect(jsonPath("$.data.dataComplete").value(false));
    }

    @Test
    @DisplayName("/tenants — 미존재 thngNo 는 404")
    void getTenants_notFound_404() throws Exception {
        mockMvc.perform(get("/api/v1/items/NOPE/tenants"))
                .andExpect(status().isNotFound());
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

    private OnbidItemDetailRaw.ApslEvlClg newAppraisal(String org, String appraiser, String ymd,
                                                       Long amount, String url) throws Exception {
        OnbidItemDetailRaw.ApslEvlClg a = new OnbidItemDetailRaw.ApslEvlClg();
        setField(a, "apslEvlOrgNm", org);
        setField(a, "apslApprNm",   appraiser);
        setField(a, "apslEvlYmd",   ymd);
        setField(a, "apslEvlAmt",   amount);
        setField(a, "urlAdr",       url);
        return a;
    }

    private OnbidItemDetailRaw.LeasInf newTenant(String type, String name, Long deposit, Long rent,
                                                 Long converted, String confirmed, String movedIn) throws Exception {
        OnbidItemDetailRaw.LeasInf t = new OnbidItemDetailRaw.LeasInf();
        setField(t, "irstDivNm",    type);
        setField(t, "cltrInprNm",   name);
        setField(t, "bidGrteeAmt",  deposit);
        setField(t, "mthrAmt",      rent);
        setField(t, "convGrteeAmt", converted);
        setField(t, "cfmtnYmd",     confirmed);
        setField(t, "mvinYmd",      movedIn);
        return t;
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
