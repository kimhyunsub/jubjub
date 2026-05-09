package com.jupjup.item;

import com.jupjup.bid.domain.BidHistory;
import com.jupjup.bid.repository.BidHistoryRepository;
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
 * {@code /items/{thngNo}/bid-history} + {@code /items/{thngNo}/schedule} 통합 테스트.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class ItemBidHistoryAndScheduleApiIntegrationTest {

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

    @Autowired MockMvc              mockMvc;
    @Autowired ItemRepository       itemRepository;
    @Autowired BidHistoryRepository bidHistoryRepository;

    @BeforeEach
    void setUp() {
        bidHistoryRepository.deleteAll();
        itemRepository.deleteAll();
    }

    @Test
    @DisplayName("/bid-history — 회차 역순 정렬, 모든 row 반환")
    void getBidHistory_returnsRowsOrderedByBidDateDesc() throws Exception {
        seedItem("BH-001", 200_000_000L, 2, ItemStatus.FAILED,
                Instant.now().minus(20, ChronoUnit.DAYS),
                Instant.now().plus(5, ChronoUnit.DAYS));

        Instant round1Open = Instant.now().minus(30, ChronoUnit.DAYS);
        Instant round2Open = Instant.now().minus(15, ChronoUnit.DAYS);
        seedBid("BH-001", 1L, 1, "유찰", null, null, round1Open);
        seedBid("BH-001", 2L, 2, "유찰", null, null, round2Open);

        mockMvc.perform(get("/api/v1/items/BH-001/bid-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.thngNo").value("BH-001"))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.items[0].bidRound").value(2))
                .andExpect(jsonPath("$.data.items[1].bidRound").value(1));
    }

    @Test
    @DisplayName("/bid-history — 미존재 thngNo 는 404")
    void getBidHistory_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/items/NOPE/bid-history"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("/bid-history — 입찰이력 없는 물건은 빈 리스트로 200")
    void getBidHistory_noHistory_returnsEmptyOk() throws Exception {
        seedItem("BH-EMPTY", 200_000_000L, 0, ItemStatus.ACTIVE,
                Instant.now().minus(2, ChronoUnit.DAYS),
                Instant.now().plus(5, ChronoUnit.DAYS));

        mockMvc.perform(get("/api/v1/items/BH-EMPTY/bid-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(0))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    @DisplayName("/schedule — 과거 회차(BidHistory) + 현재 회차(Item) 합성, 회차 ASC")
    void getSchedule_combinesHistoryWithCurrentRound() throws Exception {
        Instant currentStart = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant currentEnd   = Instant.now().plus(5, ChronoUnit.DAYS);
        seedItem("SC-001", 200_000_000L, 2, ItemStatus.FAILED, currentStart, currentEnd);

        seedBid("SC-001", 1L, 1, "유찰", null, null, Instant.now().minus(30, ChronoUnit.DAYS));
        seedBid("SC-001", 2L, 2, "유찰", null, null, Instant.now().minus(15, ChronoUnit.DAYS));

        mockMvc.perform(get("/api/v1/items/SC-001/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thngNo").value("SC-001"))
                .andExpect(jsonPath("$.data.totalRounds").value(3))
                .andExpect(jsonPath("$.data.rounds[0].round").value(1))
                .andExpect(jsonPath("$.data.rounds[0].status").value("유찰"))
                .andExpect(jsonPath("$.data.rounds[1].round").value(2))
                .andExpect(jsonPath("$.data.rounds[2].round").value(3))
                .andExpect(jsonPath("$.data.rounds[2].status").value("FAILED"))
                .andExpect(jsonPath("$.data.rounds[2].bidStartDt").exists())
                .andExpect(jsonPath("$.data.rounds[2].bidEndDt").exists())
                .andExpect(jsonPath("$.data.rounds[2].openDt").doesNotExist());
    }

    @Test
    @DisplayName("/schedule — 동일 회차가 BidHistory 에 있으면 Item 현재 회차 미추가")
    void getSchedule_doesNotDuplicateCurrentRound() throws Exception {
        Instant start = Instant.now().minus(2, ChronoUnit.DAYS);
        Instant end   = Instant.now().plus(2, ChronoUnit.DAYS);
        // failCount=0 → currentRound=1, BidHistory 에도 round=1 row 존재 → 중복 추가되면 안 됨
        seedItem("SC-DUP", 150_000_000L, 0, ItemStatus.ACTIVE, start, end);
        seedBid("SC-DUP", 1L, 1, "유찰", null, null, Instant.now().minus(1, ChronoUnit.DAYS));

        mockMvc.perform(get("/api/v1/items/SC-DUP/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRounds").value(1))
                .andExpect(jsonPath("$.data.rounds[0].round").value(1))
                .andExpect(jsonPath("$.data.rounds[0].status").value("유찰"));
    }

    @Test
    @DisplayName("/schedule — 미존재 thngNo 는 404")
    void getSchedule_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/items/NOPE/schedule"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private void seedItem(String thngNo, long appraisal, int failCount,
                          ItemStatus status, Instant bidStartDt, Instant bidEndDt) {
        try {
            var ctor = Item.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            Item item = ctor.newInstance();
            setField(item, "thngNo",          thngNo);
            setField(item, "itemName",        "테스트 " + thngNo);
            setField(item, "sido",            "서울특별시");
            setField(item, "sigungu",         "강남구");
            setField(item, "appraisalPrice",  appraisal);
            setField(item, "minBidPrice",     appraisal * 80 / 100);
            setField(item, "reductionRate",   BigDecimal.valueOf(80));
            setField(item, "failCount",       failCount);
            setField(item, "status",          status);
            setField(item, "detailCollected", false);
            Instant now = Instant.now();
            setField(item, "cachedAt",        now);
            setField(item, "createdAt",       now);
            setField(item, "updatedAt",       now);
            setField(item, "bidStartDt",      bidStartDt);
            setField(item, "bidEndDt",        bidEndDt);
            itemRepository.save(item);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void seedBid(String thngNo, long pbctNo, int round, String result,
                         BigDecimal bidRate, Long winningPrice, Instant bidDate) {
        try {
            var ctor = BidHistory.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            BidHistory h = ctor.newInstance();
            setField(h, "thngNo",       thngNo);
            setField(h, "pbctNo",       pbctNo);
            setField(h, "bidRound",     round);
            setField(h, "bidResult",    result);
            setField(h, "bidRate",      bidRate);
            setField(h, "winningPrice", winningPrice);
            setField(h, "bidDate",      bidDate);
            Instant now = Instant.now();
            setField(h, "collectedAt",  now);
            setField(h, "createdAt",    now);
            setField(h, "updatedAt",    now);
            bidHistoryRepository.save(h);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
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
