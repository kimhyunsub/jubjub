package com.jupjup.scheduler;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jupjup.infra.onbid.ApiQuotaManager;
import com.jupjup.infra.onbid.OnbidApiClient;
import com.jupjup.infra.onbid.dto.OnbidApiResponse;
import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.infra.onbid.dto.OnbidItemRaw;
import com.jupjup.item.domain.Item;
import com.jupjup.item.domain.ItemStatus;
import com.jupjup.item.repository.ItemRepository;
import com.jupjup.scheduler.domain.CollectStatus;
import com.jupjup.scheduler.repository.CollectLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * ItemCollectService 통합 테스트.
 *
 * <p>Testcontainers PostgreSQL 에 실제 Flyway 마이그레이션을 적용하고,
 * 온비드 API 는 {@code @MockBean} 으로 대체하여 upsert 로직을 검증한다.</p>
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@Transactional
class ItemCollectServiceIntegrationTest {

    private static final ObjectMapper TEST_MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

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
    ItemCollectService collectService;

    @Autowired
    ItemRepository itemRepository;

    @Autowired
    CollectLogRepository collectLogRepository;

    // 외부 API 의존성은 Mock 으로 대체
    @MockBean
    OnbidApiClient mockApiClient;

    @MockBean
    ApiQuotaManager mockQuotaManager;

    @BeforeEach
    void setUp() {
        itemRepository.deleteAll();
        collectLogRepository.deleteAll();

        doNothing().when(mockQuotaManager).checkQuota();
        when(mockQuotaManager.getQuotaLeft()).thenReturn(850);
    }

    @Test
    @DisplayName("신규 물건 수집 시 INSERT — ACTIVE 상태로 저장")
    void collectApartmentList_newItem_insertsAsActive() {
        OnbidItemRaw raw = buildRaw("2024-001-001", "서울 강남구 아파트", "진행");
        OnbidApiResponse<List<OnbidItemRaw>> response = buildListResponse(List.of(raw), 1, 1);
        when(mockApiClient.fetchApartmentList(1, 100)).thenReturn(response);

        int count = collectService.collectApartmentList();

        assertThat(count).isEqualTo(1);
        Item saved = itemRepository.findByThngNo("2024-001-001").orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(ItemStatus.ACTIVE);
        assertThat(saved.getDetailCollected()).isFalse();
        assertThat(saved.getItemName()).isEqualTo("서울 강남구 아파트");
        assertThat(saved.getAppraisalPrice()).isEqualTo(250_000_000L);
    }

    @Test
    @DisplayName("기존 물건 재수집 시 UPDATE — thngNo 기준 upsert, 중복 INSERT 없음")
    void collectApartmentList_existingItem_updatesFields() {
        OnbidApiResponse<List<OnbidItemRaw>> firstResp = buildListResponse(
                List.of(buildRaw("2024-001-001", "강남 아파트 (첫 수집)", "진행")), 1, 1);
        when(mockApiClient.fetchApartmentList(1, 100)).thenReturn(firstResp);
        collectService.collectApartmentList();

        OnbidApiResponse<List<OnbidItemRaw>> secondResp = buildListResponse(
                List.of(buildRaw("2024-001-001", "강남 아파트 (재수집)", "유찰")), 1, 1);
        when(mockApiClient.fetchApartmentList(1, 100)).thenReturn(secondResp);
        collectService.collectApartmentList();

        assertThat(itemRepository.count()).isEqualTo(1);
        Item updated = itemRepository.findByThngNo("2024-001-001").orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(ItemStatus.FAILED);
        assertThat(updated.getItemName()).isEqualTo("강남 아파트 (재수집)");
    }

    @Test
    @DisplayName("수집 완료 후 CollectLog 가 SUCCESS 상태로 저장")
    void collectApartmentList_success_savesCollectLog() {
        OnbidApiResponse<List<OnbidItemRaw>> response = buildListResponse(
                List.of(buildRaw("2024-002-001", "수원 아파트", "진행")), 1, 1);
        when(mockApiClient.fetchApartmentList(1, 100)).thenReturn(response);

        collectService.collectApartmentList();

        var logs = collectLogRepository.findAll();
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).getStatus()).isEqualTo(CollectStatus.SUCCESS);
        assertThat(logs.get(0).getCollectedCount()).isEqualTo(1);
        assertThat(logs.get(0).getCollectType()).isEqualTo("APARTMENT_LIST");
    }

    @Test
    @DisplayName("상세 수집: detail_collected=false 항목이 업데이트됨")
    void collectPendingDetails_pendingItem_updatesDetailCollected() {
        OnbidApiResponse<List<OnbidItemRaw>> listResp = buildListResponse(
                List.of(buildRaw("2024-003-001", "마포 아파트", "진행")), 1, 1);
        when(mockApiClient.fetchApartmentList(1, 100)).thenReturn(listResp);
        collectService.collectApartmentList();

        OnbidApiResponse<OnbidItemDetailRaw> detailResp =
                buildDetailResponse(buildDetailRaw("2024-003-001"));
        when(mockApiClient.fetchItemDetail("2024-003-001")).thenReturn(detailResp);

        int count = collectService.collectPendingDetails();

        assertThat(count).isEqualTo(1);
        Item item = itemRepository.findByThngNo("2024-003-001").orElseThrow();
        assertThat(item.getDetailCollected()).isTrue();
        assertThat(item.getDetailCollectedAt()).isNotNull();
    }

    @Test
    @DisplayName("cltrMngNo 누락 항목은 skip 되어 저장되지 않음")
    void collectApartmentList_nullThngNo_skipped() {
        OnbidItemRaw validRaw = buildRaw("2024-004-001", "정상 아파트", "진행");
        OnbidItemRaw nullThng = buildRawWithNullThngNo();

        OnbidApiResponse<List<OnbidItemRaw>> response = buildListResponse(
                List.of(validRaw, nullThng), 1, 2);
        when(mockApiClient.fetchApartmentList(1, 100)).thenReturn(response);

        collectService.collectApartmentList();

        assertThat(itemRepository.count()).isEqualTo(1);
    }

    // ----------------------------------------------------------------
    // Test helpers
    // ----------------------------------------------------------------

    private OnbidItemRaw buildRaw(String cltrMngNo, String name, String pbctStatNm) {
        try {
            String json = """
                    {
                      "cltrMngNo": "%s",
                      "onbidPbancNo": 1001,
                      "onbidCltrNm": "%s",
                      "lctnSdnm": "서울특별시",
                      "lctnSggnm": "강남구",
                      "lctnEmdNm": "역삼동",
                      "apslEvlAmt": 250000000,
                      "frstBidPrc": 250000000,
                      "apslPrcCtrsLowstBidRto": 70.00,
                      "bidPrgnNft": 1,
                      "cltrBidBgngDt": "20260401",
                      "cltrBidEndDt": "20260430",
                      "pbctStatNm": "%s"
                    }
                    """.formatted(cltrMngNo, name, pbctStatNm);
            return TEST_MAPPER.readValue(json, OnbidItemRaw.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private OnbidItemRaw buildRawWithNullThngNo() {
        try {
            String json = """
                    {
                      "onbidCltrNm": "cltrMngNo 없는 항목",
                      "apslEvlAmt": 100000000
                    }
                    """;
            return TEST_MAPPER.readValue(json, OnbidItemRaw.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private OnbidItemDetailRaw buildDetailRaw(String cltrMngNo) {
        try {
            String json = """
                    {
                      "cltrMngNo": "%s",
                      "onbidCltrNm": "상세 아파트",
                      "apslEvlAmt": 250000000,
                      "frstBidPrc": 250000000,
                      "apslPrcCtrsLowstBidRto": 70.00,
                      "bidPrgnNft": 1,
                      "lctnSdnm": "서울특별시",
                      "lctnSggnm": "강남구",
                      "lctnEmdNm": "역삼동",
                      "cltrRadr": "서울특별시 강남구 테헤란로 123",
                      "zadrNm": "서울특별시 강남구 역삼동 123-45",
                      "locVntyPscdCont": "테헤란로 인접",
                      "utlzPscdCont": "주거용",
                      "icdlCdtnCont": "관리비 별도",
                      "cltrEtcCont": "전용면적 84.5㎡ / 7층",
                      "pbctStatNm": "진행"
                    }
                    """.formatted(cltrMngNo);
            return TEST_MAPPER.readValue(json, OnbidItemDetailRaw.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private OnbidApiResponse<List<OnbidItemRaw>> buildListResponse(
            List<OnbidItemRaw> items, int page, int totalCount) {
        OnbidApiResponse<List<OnbidItemRaw>> response = mock(OnbidApiResponse.class);
        when(response.isSuccess()).thenReturn(true);
        when(response.getItem()).thenReturn(items);
        when(response.getTotalCount()).thenReturn(totalCount);
        when(response.getPageNo()).thenReturn(page);
        when(response.getNumOfRows()).thenReturn(100);
        return response;
    }

    @SuppressWarnings("unchecked")
    private OnbidApiResponse<OnbidItemDetailRaw> buildDetailResponse(OnbidItemDetailRaw detail) {
        OnbidApiResponse<OnbidItemDetailRaw> response = mock(OnbidApiResponse.class);
        when(response.isSuccess()).thenReturn(true);
        when(response.getItem()).thenReturn(detail);
        return response;
    }
}
