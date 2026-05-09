package com.jupjup.infra.onbid;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.jupjup.infra.onbid.dto.OnbidApiResponse;
import com.jupjup.infra.onbid.dto.OnbidBidResultDetailRaw;
import com.jupjup.infra.onbid.dto.OnbidBidResultRaw;
import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.infra.onbid.dto.OnbidItemRaw;
import com.jupjup.infra.onbid.exception.OnbidApiException;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 차세대 OnbidApiClient 단위 테스트.
 * MockWebServer 를 사용하여 실제 API 호출 없이 검증.
 */
class OnbidApiClientTest {

    private MockWebServer mockServer;
    private OnbidApiClient client;

    /** 차세대 list 응답 — 다건 (Array). 외곽 response wrapper 없음. */
    private static final String LIST_RESPONSE_MULTI = """
            {
              "header": { "resultCode": "00", "resultMsg": "NORMAL SERVICE." },
              "body": {
                "items": {
                  "item": [
                    {
                      "cltrMngNo": "2024-001-001",
                      "onbidCltrno": 1001,
                      "onbidPbancNo": 5001,
                      "onbidCltrNm": "서울 강남구 아파트",
                      "lctnSdnm": "서울특별시",
                      "lctnSggnm": "강남구",
                      "lctnEmdNm": "역삼동",
                      "apslEvlAmt": 250000000,
                      "frstBidPrc": 250000000,
                      "apslPrcCtrsLowstBidRto": 70.00,
                      "cltrBidBgngDt": "20260401",
                      "cltrBidEndDt": "20260415",
                      "dspsMthodNm": "공매",
                      "pbctStatNm": "진행"
                    },
                    {
                      "cltrMngNo": "2024-002-001",
                      "onbidCltrno": 1002,
                      "onbidPbancNo": 5002,
                      "onbidCltrNm": "경기 수원시 아파트",
                      "lctnSdnm": "경기도",
                      "lctnSggnm": "수원시 팔달구",
                      "lctnEmdNm": "인계동",
                      "apslEvlAmt": 150000000,
                      "frstBidPrc": 150000000,
                      "apslPrcCtrsLowstBidRto": 100.00,
                      "cltrBidBgngDt": "20260401",
                      "cltrBidEndDt": "20260415",
                      "dspsMthodNm": "공매",
                      "pbctStatNm": "진행"
                    }
                  ]
                },
                "numOfRows": "100",
                "pageNo": "1",
                "totalCount": "2"
              }
            }
            """;

    /** 차세대 list 응답 — 1건 (Object). ACCEPT_SINGLE_VALUE_AS_ARRAY 검증. */
    private static final String LIST_RESPONSE_SINGLE = """
            {
              "header": { "resultCode": "00", "resultMsg": "NORMAL SERVICE." },
              "body": {
                "items": {
                  "item": {
                    "cltrMngNo": "2024-003-001",
                    "onbidCltrNm": "단건 아파트",
                    "apslEvlAmt": 200000000,
                    "frstBidPrc": 200000000,
                    "apslPrcCtrsLowstBidRto": 70.00,
                    "lctnSdnm": "서울특별시",
                    "lctnSggnm": "서초구",
                    "pbctStatNm": "유찰"
                  }
                },
                "numOfRows": "100",
                "pageNo": "1",
                "totalCount": "1"
              }
            }
            """;

    /** 상세 응답 — 차세대 (15157247). */
    private static final String DETAIL_RESPONSE = """
            {
              "header": { "resultCode": "00", "resultMsg": "NORMAL SERVICE." },
              "body": {
                "items": {
                  "item": {
                    "cltrMngNo": "2024-001-001",
                    "onbidCltrNm": "서울 강남구 아파트",
                    "apslEvlAmt": 250000000,
                    "frstBidPrc": 250000000,
                    "apslPrcCtrsLowstBidRto": 70.00,
                    "bidPrgnNft": 3,
                    "lctnSdnm": "서울특별시",
                    "lctnSggnm": "강남구",
                    "lctnEmdNm": "역삼동",
                    "cltrRadr": "서울특별시 강남구 테헤란로 123",
                    "zadrNm": "서울특별시 강남구 역삼동 123-45",
                    "cltrEtcCont": "전용면적 84.5㎡ / 7층",
                    "pbctStatNm": "진행"
                  }
                }
              }
            }
            """;

    /** 입찰결과 list 응답 — 차세대 (15157252). */
    private static final String BID_RSLT_LIST_RESPONSE = """
            {
              "header": { "resultCode": "00", "resultMsg": "NORMAL SERVICE." },
              "body": {
                "items": {
                  "item": [
                    {
                      "cltrMngNo": "2024-001-001",
                      "onbidCltrno": 1001,
                      "onbidPbancNo": 5001,
                      "onbidCltrNm": "서울 강남구 아파트",
                      "apslEvlAmt": 250000000,
                      "scfbAmt": "220000000",
                      "apslPrcCtrsScfbPrcRto": 88.00,
                      "lowstBidCtrsScfbPrcRto": 105.00,
                      "vldBddrNope": 5,
                      "nfctBddrNope": 0,
                      "cltrOpbdDt": "20260415",
                      "pbctStatNm": "낙찰"
                    }
                  ]
                },
                "numOfRows": "100",
                "pageNo": "1",
                "totalCount": "1"
              }
            }
            """;

    /** 입찰결과 detail 응답 — 차세대 (15157254). */
    private static final String BID_RSLT_DETAIL_RESPONSE = """
            {
              "header": { "resultCode": "00", "resultMsg": "NORMAL SERVICE." },
              "body": {
                "items": {
                  "item": {
                    "cltrMngNo": "2024-001-001",
                    "onbidCltrno": 1001,
                    "onbidPbancNo": 5001,
                    "onbidPbancNm": "강남구 아파트 공매 1차",
                    "pbancMngNo": "PBANC-001",
                    "orgNm": "한국자산관리공사",
                    "apslEvlAmt": 250000000,
                    "scfbAmt": "220000000",
                    "apslPrcCtrsScfbPrcRto": 88.00,
                    "vldBddrNope": 5,
                    "nfctBddrNope": 0,
                    "bidMthodNm": "최고가입찰",
                    "cltrBidBgngDt": "20260413090000",
                    "cltrBidEndDt": "20260415170000",
                    "opbdBgngDt": "20260416100000",
                    "opbdCmptnDt": "20260416103000",
                    "pbctStatNm": "낙찰"
                  }
                }
              }
            }
            """;

    private static final String ERROR_RESPONSE = """
            {
              "header": { "resultCode": "99", "resultMsg": "SERVICE ERROR." },
              "body": { "items": null }
            }
            """;

    @BeforeEach
    void setUp() throws IOException {
        mockServer = new MockWebServer();
        mockServer.start();

        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

        WebClient webClient = WebClient.builder()
                .baseUrl(mockServer.url("/").toString())
                .build();

        client = new OnbidApiClient(webClient, mapper);
        ReflectionTestUtils.setField(client, "serviceKey", "test-key");
    }

    @AfterEach
    void tearDown() throws IOException {
        mockServer.shutdown();
    }

    @Test
    @DisplayName("목록 조회 정상 응답 — 2건 파싱 (차세대 wrapper)")
    void fetchApartmentList_success_returnsItems() {
        mockServer.enqueue(new MockResponse()
                .setBody(LIST_RESPONSE_MULTI)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        OnbidApiResponse<List<OnbidItemRaw>> response = client.fetchApartmentList(1, 100);

        assertThat(response.isSuccess()).isTrue();
        List<OnbidItemRaw> items = response.getItem();
        assertThat(items).hasSize(2);
        assertThat(items.get(0).getCltrMngNo()).isEqualTo("2024-001-001");
        assertThat(items.get(0).getApslEvlAmt()).isEqualTo(250_000_000L);
        assertThat(items.get(1).getCltrMngNo()).isEqualTo("2024-002-001");
        assertThat(response.getTotalCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("목록 1건 응답 (Object) — ACCEPT_SINGLE_VALUE_AS_ARRAY 로 List 파싱")
    void fetchApartmentList_singleItem_parsedAsList() {
        mockServer.enqueue(new MockResponse()
                .setBody(LIST_RESPONSE_SINGLE)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        OnbidApiResponse<List<OnbidItemRaw>> response = client.fetchApartmentList(1, 100);

        assertThat(response.isSuccess()).isTrue();
        List<OnbidItemRaw> items = response.getItem();
        assertThat(items).hasSize(1);
        assertThat(items.get(0).getCltrMngNo()).isEqualTo("2024-003-001");
        assertThat(items.get(0).getPbctStatNm()).isEqualTo("유찰");
    }

    @Test
    @DisplayName("목록 요청 시 serviceKey, resultType=json, cltrUsgMclsCtgrId=10200 파라미터 포함")
    void fetchApartmentList_requestParams_includesRequiredParams() throws InterruptedException {
        mockServer.enqueue(new MockResponse()
                .setBody(LIST_RESPONSE_MULTI)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        client.fetchApartmentList(2, 50);

        RecordedRequest request = mockServer.takeRequest();
        String path = request.getPath();
        assertThat(path).contains("serviceKey=test-key");
        assertThat(path).contains("resultType=json");
        assertThat(path).contains("cltrUsgMclsCtgrId=10200");
        assertThat(path).contains("cltrUsgLclsCtgrId=10000");
        assertThat(path).contains("pageNo=2");
        assertThat(path).contains("numOfRows=50");
    }

    @Test
    @DisplayName("상세 조회 정상 응답 파싱")
    void fetchItemDetail_success_returnsDetail() {
        mockServer.enqueue(new MockResponse()
                .setBody(DETAIL_RESPONSE)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        OnbidApiResponse<OnbidItemDetailRaw> response = client.fetchItemDetail("2024-001-001");

        assertThat(response.isSuccess()).isTrue();
        OnbidItemDetailRaw detail = response.getItem();
        assertThat(detail.getCltrMngNo()).isEqualTo("2024-001-001");
        assertThat(detail.getOnbidCltrNm()).isEqualTo("서울 강남구 아파트");
        assertThat(detail.getApslEvlAmt()).isEqualTo(250_000_000L);
        assertThat(detail.getCltrRadr()).isEqualTo("서울특별시 강남구 테헤란로 123");
        assertThat(detail.getCltrEtcCont()).isEqualTo("전용면적 84.5㎡ / 7층");
    }

    @Test
    @DisplayName("상세 요청 시 cltrMngNo 파라미터 포함")
    void fetchItemDetail_requestParams_includesCltrMngNo() throws InterruptedException {
        mockServer.enqueue(new MockResponse()
                .setBody(DETAIL_RESPONSE)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        client.fetchItemDetail("2024-001-001");

        RecordedRequest request = mockServer.takeRequest();
        assertThat(request.getPath()).contains("cltrMngNo=2024-001-001");
    }

    @Test
    @DisplayName("온비드 오류 응답 (resultCode != 00) 시 OnbidApiException 발생")
    void fetchApartmentList_errorResponse_throwsException() {
        mockServer.enqueue(new MockResponse()
                .setBody(ERROR_RESPONSE)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        assertThatThrownBy(() -> client.fetchApartmentList(1, 100))
                .isInstanceOf(OnbidApiException.class)
                .hasMessageContaining("resultCode=99");
    }

    @Test
    @DisplayName("HTTP 5xx 응답 시 OnbidApiException 발생")
    void fetchApartmentList_http500_throwsException() {
        mockServer.enqueue(new MockResponse().setResponseCode(500).setBody("Internal Server Error"));

        assertThatThrownBy(() -> client.fetchApartmentList(1, 100))
                .isInstanceOf(OnbidApiException.class);
    }

    @Test
    @DisplayName("입찰결과 목록 조회 정상 응답 파싱")
    void fetchBidResultList_success_returnsItems() {
        mockServer.enqueue(new MockResponse()
                .setBody(BID_RSLT_LIST_RESPONSE)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        OnbidApiResponse<List<OnbidBidResultRaw>> response =
                client.fetchBidResultList(1, 100, "0007", "20260408", "20260415");

        assertThat(response.isSuccess()).isTrue();
        List<OnbidBidResultRaw> items = response.getItem();
        assertThat(items).hasSize(1);
        OnbidBidResultRaw first = items.get(0);
        assertThat(first.getCltrMngNo()).isEqualTo("2024-001-001");
        assertThat(first.getApslEvlAmt()).isEqualTo(250_000_000L);
        // V2.1: scfbAmt 는 VARCHAR (복수입찰 시 파이프 구분 가능)
        assertThat(first.getScfbAmt()).isEqualTo("220000000");
        assertThat(first.getApslPrcCtrsScfbPrcRto()).isEqualByComparingTo(new java.math.BigDecimal("88.00"));
        assertThat(first.getVldBddrNope()).isEqualTo(5);
        assertThat(first.getPbctStatNm()).isEqualTo("낙찰");
    }

    @Test
    @DisplayName("입찰결과 목록 요청 시 필수 파라미터(cltrTypeCd, prptDivCd, opbdDt*) + 카테고리 필터 포함")
    void fetchBidResultList_requestParams_includesFilters() throws InterruptedException {
        mockServer.enqueue(new MockResponse()
                .setBody(BID_RSLT_LIST_RESPONSE)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        client.fetchBidResultList(3, 50, "0007,0010", "20260401", "20260415");

        RecordedRequest request = mockServer.takeRequest();
        String path = request.getPath();
        assertThat(path).contains("serviceKey=test-key");
        assertThat(path).contains("resultType=json");
        // 가이드 08 §1.2.3 필수 파라미터
        assertThat(path).contains("cltrTypeCd=0001");
        // prptDivCd 는 콤마 구분 복수 (Spring UriBuilder 는 콤마를 raw 그대로 전송)
        assertThat(path).contains("prptDivCd=0007,0010");
        assertThat(path).contains("opbdDtStart=20260401");
        assertThat(path).contains("opbdDtEnd=20260415");
        // 옵션 카테고리 필터
        assertThat(path).contains("cltrUsgLclsCtgrId=10000");
        assertThat(path).contains("cltrUsgMclsCtgrId=10200");
        assertThat(path).contains("pageNo=3");
        assertThat(path).contains("numOfRows=50");
        assertThat(path).contains("getCltrBidRsltList");
    }

    @Test
    @DisplayName("입찰결과 상세 조회 정상 응답 파싱")
    void fetchBidResultDetail_success_returnsDetail() {
        mockServer.enqueue(new MockResponse()
                .setBody(BID_RSLT_DETAIL_RESPONSE)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        OnbidApiResponse<OnbidBidResultDetailRaw> response =
                client.fetchBidResultDetail("2024-001-001");

        assertThat(response.isSuccess()).isTrue();
        OnbidBidResultDetailRaw detail = response.getItem();
        // 상속받은 list 필드
        assertThat(detail.getCltrMngNo()).isEqualTo("2024-001-001");
        assertThat(detail.getScfbAmt()).isEqualTo("220000000");
        // 상세 전용 필드
        assertThat(detail.getOnbidPbancNm()).isEqualTo("강남구 아파트 공매 1차");
        assertThat(detail.getPbancMngNo()).isEqualTo("PBANC-001");
        assertThat(detail.getOrgNm()).isEqualTo("한국자산관리공사");
        assertThat(detail.getOpbdBgngDt()).isEqualTo("20260416100000");
    }

    @Test
    @DisplayName("입찰결과 상세 요청 시 cltrMngNo + getCltrBidRsltDtl 포함")
    void fetchBidResultDetail_requestParams_includesCltrMngNo() throws InterruptedException {
        mockServer.enqueue(new MockResponse()
                .setBody(BID_RSLT_DETAIL_RESPONSE)
                .addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));

        client.fetchBidResultDetail("2024-001-001");

        RecordedRequest request = mockServer.takeRequest();
        String path = request.getPath();
        assertThat(path).contains("cltrMngNo=2024-001-001");
        assertThat(path).contains("getCltrBidRsltDtl");
    }
}
