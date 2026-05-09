package com.jupjup.item;

import com.jupjup.infra.onbid.OnbidApiClient;
import com.jupjup.infra.onbid.dto.OnbidApiResponse;
import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.item.domain.Item;
import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.repository.ItemRepository;
import com.jupjup.scheduler.ItemCollectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.cache.CacheManager;
import org.springframework.test.annotation.Commit;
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

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * GET /api/v1/items/{thngNo} 통합 테스트.
 * Testcontainers PostgreSQL 을 사용하여 실제 DB 환경에서 검증한다.
 *
 * <p>시나리오:
 * <ol>
 *   <li>ACTIVE + detail_collected=true  → 200, dataComplete=true, gdsDetail 있음</li>
 *   <li>ACTIVE + detail_collected=false → 206, dataComplete=false, gdsDetail=null, 수집 중 메시지</li>
 *   <li>SOLD                            → 200, 낙찰 완료 메시지</li>
 *   <li>CANCELLED                       → 200, 취소/취하 메시지</li>
 *   <li>미존재 thngNo                   → 404, 물건을 찾을 수 없습니다.</li>
 *   <li>캐시 재요청 시 DB 쿼리 미발생    → Cacheable 동작 검증</li>
 * </ol>
 * </p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Transactional
class ItemDetailApiIntegrationTest {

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

    @Autowired
    CacheManager cacheManager;

    @Autowired
    ItemCollectService itemCollectService;

    @MockBean
    OnbidApiClient onbidApiClient;

    @BeforeEach
    void setUp() throws Exception {
        itemRepository.deleteAll();
        // 캐시 초기화 (테스트 간 간섭 방지)
        var cache = cacheManager.getCache("itemDetail");
        if (cache != null) {
            cache.clear();
        }
    }

    // ----------------------------------------------------------------
    // 시나리오 1: ACTIVE + detail_collected=true → 200
    // ----------------------------------------------------------------

    @Test
    @DisplayName("ACTIVE + 상세수집완료 → 200 OK, dataComplete=true, gdsDetail 있음")
    void getItemDetail_activeDetailCollected_returns200() throws Exception {
        saveItem("DETAIL001", ItemStatus.ACTIVE, true, "전용면적 84.99㎡, 10층");

        mockMvc.perform(get("/api/v1/items/DETAIL001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.thngNo").value("DETAIL001"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.dataComplete").value(true))
                .andExpect(jsonPath("$.data.gdsDetail").value("전용면적 84.99㎡, 10층"))
                .andExpect(jsonPath("$.message").isEmpty());
    }

    // ----------------------------------------------------------------
    // 시나리오 2: ACTIVE + detail_collected=false → 206
    // ----------------------------------------------------------------

    @Test
    @DisplayName("ACTIVE + 상세미수집 → 206 Partial Content, dataComplete=false, 수집 중 메시지")
    void getItemDetail_activeDetailNotCollected_returns206() throws Exception {
        saveItem("DETAIL002", ItemStatus.ACTIVE, false, null);

        mockMvc.perform(get("/api/v1/items/DETAIL002"))
                .andExpect(status().isPartialContent())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.thngNo").value("DETAIL002"))
                .andExpect(jsonPath("$.data.dataComplete").value(false))
                .andExpect(jsonPath("$.data.gdsDetail").isEmpty())
                .andExpect(jsonPath("$.message").value("상세 정보를 수집 중입니다. 잠시 후 다시 확인해주세요."));
    }

    // ----------------------------------------------------------------
    // 시나리오 3: SOLD → 200 + 낙찰 완료 메시지
    // ----------------------------------------------------------------

    @Test
    @DisplayName("SOLD 상태 → 200 OK, 낙찰 완료 메시지 (목록 숨김이지만 상세는 노출)")
    void getItemDetail_soldItem_returns200WithSoldMessage() throws Exception {
        saveItem("DETAIL003", ItemStatus.SOLD, true, null);

        mockMvc.perform(get("/api/v1/items/DETAIL003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("SOLD"))
                .andExpect(jsonPath("$.message").value("낙찰 완료된 물건입니다."));
    }

    // ----------------------------------------------------------------
    // 시나리오 4: CANCELLED → 200 + 취소/취하 메시지
    // ----------------------------------------------------------------

    @Test
    @DisplayName("CANCELLED 상태 → 200 OK, 취소/취하 메시지")
    void getItemDetail_cancelledItem_returns200WithCancelledMessage() throws Exception {
        saveItem("DETAIL004", ItemStatus.CANCELLED, true, null);

        mockMvc.perform(get("/api/v1/items/DETAIL004"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.message").value("취소/취하된 물건입니다."));
    }

    // ----------------------------------------------------------------
    // 시나리오 5: 미존재 thngNo → 404
    // ----------------------------------------------------------------

    @Test
    @DisplayName("존재하지 않는 thngNo → 404, 물건을 찾을 수 없습니다.")
    void getItemDetail_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/items/NONEXISTENT"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("물건을 찾을 수 없습니다."));
    }

    // ----------------------------------------------------------------
    // 시나리오 6: 캐시 재요청 — 두 번째 요청은 캐시에서 응답
    // ----------------------------------------------------------------

    @Test
    @DisplayName("동일 thngNo 두 번 요청 시 캐시에 적재되어 일관된 응답 반환")
    void getItemDetail_cachedRequest_returnsSameResponse() throws Exception {
        saveItem("DETAIL005", ItemStatus.ACTIVE, true, "전용면적 59.99㎡");

        // 첫 번째 요청 — DB 조회 후 캐시 적재
        mockMvc.perform(get("/api/v1/items/DETAIL005"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thngNo").value("DETAIL005"))
                .andExpect(jsonPath("$.data.gdsDetail").value("전용면적 59.99㎡"));

        // 캐시에 해당 키가 존재하는지 검증
        var cache = cacheManager.getCache("itemDetail");
        assert cache != null;
        assert cache.get("DETAIL005") != null : "첫 번째 요청 후 캐시에 저장되어 있어야 합니다.";

        // 두 번째 요청 — 캐시 히트
        mockMvc.perform(get("/api/v1/items/DETAIL005"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thngNo").value("DETAIL005"));
    }

    // ----------------------------------------------------------------
    // 응답 필드 완전성 검증
    // ----------------------------------------------------------------

    @Test
    @DisplayName("상세 응답에 필수 필드가 모두 포함되어 있음")
    void getItemDetail_responseContainsRequiredFields() throws Exception {
        saveItem("DETAIL006", ItemStatus.ACTIVE, true, "상세설명");

        mockMvc.perform(get("/api/v1/items/DETAIL006"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").exists())
                .andExpect(jsonPath("$.data.thngNo").exists())
                .andExpect(jsonPath("$.data.itemName").exists())
                .andExpect(jsonPath("$.data.itemAddress").exists())
                .andExpect(jsonPath("$.data.sido").exists())
                .andExpect(jsonPath("$.data.sigungu").exists())
                .andExpect(jsonPath("$.data.appraisalPrice").exists())
                .andExpect(jsonPath("$.data.minBidPrice").exists())
                .andExpect(jsonPath("$.data.failCount").exists())
                .andExpect(jsonPath("$.data.status").exists())
                .andExpect(jsonPath("$.data.dataComplete").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    // ----------------------------------------------------------------
    // 시나리오 7: 부분 데이터 캐시 stale 탐지
    //   206(partial) 캐시 적재 후 스케줄러 상세 수집 성공 시
    //   evict가 트리거되어 재요청 시 200(complete)를 반환해야 함
    // ----------------------------------------------------------------

    /**
     * 시나리오 7: detailCollected=false 상태가 캐시에 적재된 후,
     * ItemCollectService.collectPendingDetails() 가 실행되면
     * 해당 thngNo 의 캐시가 evict 되고,
     * 재요청 시 200 + dataComplete=true + gdsDetail non-null 이 반환된다.
     *
     * <p>주의: collectPendingDetails() 내부 @Transactional 이 실제 커밋되어야 DB에 반영되므로
     * 이 테스트는 @Commit 으로 트랜잭션을 커밋한다.
     * @BeforeEach 의 deleteAll() 이 각 테스트 시작 시 DB를 초기화하므로 격리는 유지된다.</p>
     */
    @Test
    @Commit
    @DisplayName("206 캐시 적재 후 스케줄러 상세 수집 시 evict → 재요청 200 + dataComplete=true")
    void getItemDetail_afterDetailCollected_cacheEvictedAndReturns200() throws Exception {
        // 1. detailCollected=false 아이템 저장 (클래스 레벨 @Transactional + @Commit 으로 커밋됨)
        saveItem("DETAIL007", ItemStatus.ACTIVE, false, null);

        // 2. 첫 번째 GET 요청 → 206, dataComplete=false, 캐시 적재
        mockMvc.perform(get("/api/v1/items/DETAIL007"))
                .andExpect(status().isPartialContent())
                .andExpect(jsonPath("$.data.dataComplete").value(false))
                .andExpect(jsonPath("$.data.gdsDetail").isEmpty())
                .andExpect(jsonPath("$.message").value("상세 정보를 수집 중입니다. 잠시 후 다시 확인해주세요."));

        // 캐시에 부분 데이터가 적재되었음을 검증
        var cache = cacheManager.getCache("itemDetail");
        assert cache != null;
        assert cache.get("DETAIL007") != null : "206 응답도 캐시에 적재되어 있어야 합니다.";

        // 3. OnbidApiClient mock: 상세 수집 성공 응답 stubbing
        //    OnbidApiResponse 내부 구조(response.body.items.item)가 중첩 inner class 이므로
        //    Mockito mock 으로 getItem() 만 stubbing 한다.
        OnbidItemDetailRaw detailRaw = createDetailRaw("DETAIL007", "전용면적 84.99㎡, 10층");
        @SuppressWarnings("unchecked")
        OnbidApiResponse<OnbidItemDetailRaw> detailResponse =
                org.mockito.Mockito.mock(OnbidApiResponse.class);
        when(detailResponse.getItem()).thenReturn(detailRaw);
        when(onbidApiClient.fetchItemDetail(anyString())).thenReturn(detailResponse);

        // 4. ItemCollectService.collectPendingDetails() 호출 → DB 업데이트 + 캐시 evict
        itemCollectService.collectPendingDetails();

        // 캐시가 evict 되었음을 검증 (BLOCKER 1 수정 검증)
        assert cache.get("DETAIL007") == null : "상세 수집 성공 후 캐시가 evict 되어야 합니다.";

        // 5. 재요청 → 200 + dataComplete=true + gdsDetail non-null (BLOCKER 1 수정 결과)
        //    차세대 detail composer 는 cltrEtcCont 를 "[기타사항] " prefix 로 감싼다.
        mockMvc.perform(get("/api/v1/items/DETAIL007"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thngNo").value("DETAIL007"))
                .andExpect(jsonPath("$.data.dataComplete").value(true))
                .andExpect(jsonPath("$.data.gdsDetail").value("[기타사항] 전용면적 84.99㎡, 10층"))
                .andExpect(jsonPath("$.message").isEmpty());
    }

    // ----------------------------------------------------------------
    // Test helper
    // ----------------------------------------------------------------

    private void saveItem(String thngNo, ItemStatus status, boolean detailCollected,
                          String gdsDetail) throws Exception {
        Item item = createItem(thngNo, status, detailCollected, gdsDetail);
        itemRepository.save(item);
    }

    private Item createItem(String thngNo, ItemStatus status, boolean detailCollected,
                            String gdsDetail) throws Exception {
        Item item = createItemViaReflection();
        setField(item, "thngNo", thngNo);
        setField(item, "itemName", "테스트 아파트 " + thngNo);
        setField(item, "sido", "서울특별시");
        setField(item, "sigungu", "강남구");
        setField(item, "eupMyunDong", "역삼동");
        setField(item, "itemAddress", "서울특별시 강남구 역삼동 123");
        setField(item, "appraisalPrice", 200_000_000L);
        setField(item, "minBidPrice", 160_000_000L);
        setField(item, "reductionRate", BigDecimal.valueOf(80));
        setField(item, "failCount", 0);
        setField(item, "status", status);
        setField(item, "detailCollected", detailCollected);
        setField(item, "gdsDetail", gdsDetail);
        if (detailCollected) {
            setField(item, "detailCollectedAt", Instant.now());
        }
        setField(item, "cachedAt", Instant.now());
        setField(item, "createdAt", Instant.now());
        setField(item, "updatedAt", Instant.now());
        setField(item, "bidStartDt", Instant.now());
        setField(item, "bidEndDt", Instant.now().plus(7, ChronoUnit.DAYS));
        return item;
    }

    private Item createItemViaReflection() throws Exception {
        var constructor = Item.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    private OnbidItemDetailRaw createDetailRaw(String thngNo, String gdsDetail) throws Exception {
        var constructor = OnbidItemDetailRaw.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        OnbidItemDetailRaw raw = constructor.newInstance();
        // 차세대 필드명: cltrMngNo (구 thngNo), cltrEtcCont (gdsDetail 합성 입력),
        //   pbctStatNm (구 thngStNm). cltrMngNo / pbctStatNm 은 부모 OnbidItemRaw 에 있음.
        setField(raw, "cltrMngNo", thngNo);
        setField(raw, "cltrEtcCont", gdsDetail);
        setField(raw, "pbctStatNm", "진행"); // ACTIVE 유지
        return raw;
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        // 상속 계층 포함 필드 탐색
        Class<?> clazz = target.getClass();
        while (clazz != null) {
            try {
                Field field = clazz.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        throw new NoSuchFieldException("Field '" + fieldName + "' not found in " + target.getClass());
    }
}
