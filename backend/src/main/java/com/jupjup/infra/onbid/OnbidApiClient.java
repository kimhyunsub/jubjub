package com.jupjup.infra.onbid;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jupjup.infra.onbid.dto.OnbidApiResponse;
import com.jupjup.infra.onbid.dto.OnbidBidResultDetailRaw;
import com.jupjup.infra.onbid.dto.OnbidBidResultRaw;
import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.infra.onbid.dto.OnbidItemRaw;
import com.jupjup.infra.onbid.exception.OnbidApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 차세대 온비드 OpenAPI 호출 전담 클라이언트.
 *
 * <p><strong>이 클래스 외부에서 온비드 API를 직접 호출하는 것은 CLAUDE.md 위반이다.</strong></p>
 *
 * <p>차세대 5개 API 기준 (15157207/15157247/15157252/15157254/15157216).
 * 자세한 응답 구조와 필드 매핑은 {@code docs/onbid-api-spec.md} 참조.</p>
 *
 * <p>구 API 와 달리:
 * <ul>
 *   <li>응답 wrapper 의 외곽 {@code response} 가 사라짐 (header/body 가 최상위)</li>
 *   <li>금액·면적·회차·비율 등이 진짜 number 타입</li>
 *   <li>페이징 메타({@code totalCount},{@code numOfRows},{@code pageNo})는 String</li>
 * </ul>
 * </p>
 */
@Slf4j
@Component
public class OnbidApiClient {

    // 차세대 온비드 API service paths.
    // base URL: https://apis.data.go.kr/B010003 (application.yml)
    private static final String SERVICE_RLST_LIST  = "OnbidRlstListSrvc2";
    // ⚠️ TODO: detail/bidresult service path 는 data.go.kr 페이지에서 확인 후 정정.
    //   현재는 list 패턴(OnbidRlstListSrvc2) 에서 유추한 추정값.
    private static final String SERVICE_RLST_DTL          = "OnbidRlstDtlSrvc2";
    private static final String SERVICE_BID_RSLT_LIST     = "OnbidCltrBidRsltListSrvc2";
    private static final String SERVICE_BID_RSLT_DTL      = "OnbidCltrBidRsltDtlSrvc2";

    private static final String OP_RLST_LIST       = "getRlstCltrList2";
    private static final String OP_RLST_DETAIL     = "getRlstDtlInf2";
    private static final String OP_BID_RSLT_LIST   = "getCltrBidRsltList2";
    private static final String OP_BID_RSLT_DETAIL = "getCltrBidRsltDtl2";

    // 카테고리: 부동산(대분류) / 아파트(중분류)
    private static final String CTGR_LCLS_REAL_ESTATE = "10000";
    private static final String CTGR_MCLS_APARTMENT   = "10200";

    // 입찰결과 목록 필수 필터.
    //   cltrTypeCd 0001 = 부동산 (가이드 08 §1.2.3)
    private static final String CLTR_TYPE_REAL_ESTATE = "0001";

    // 부동산 물건목록 v2 필수 필터.
    //   prptDivCd  0007=압류재산, 0005=기타일반재산 (가이드 01)
    //   pvctTrgtYn 수의계약가능여부 — 일반 공매만 수집하므로 N 고정.
    private static final String PRPT_DIV_PUBLIC_AUCTION = "0007,0005";
    private static final String PVCT_TRGT_YN_NO         = "N";

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${onbid.api.service-key}")
    private String serviceKey;

    public OnbidApiClient(
            @Qualifier("onbidWebClient") WebClient webClient,
            ObjectMapper objectMapper) {
        this.webClient = webClient;
        this.objectMapper = objectMapper;
    }

    // ----------------------------------------------------------------
    // Public API
    // ----------------------------------------------------------------

    /**
     * 아파트 공매 목록 조회 (cltrUsgMclsCtgrId=10200).
     *
     * @param page      1부터 시작하는 페이지 번호
     * @param numOfRows 페이지당 행 수
     * @return 차세대 응답 (body.items.item = List&lt;OnbidItemRaw&gt;)
     */
    public OnbidApiResponse<List<OnbidItemRaw>> fetchApartmentList(int page, int numOfRows) {
        log.debug("온비드(차세대) 목록 조회: page={}, rows={}", page, numOfRows);

        String responseBody = webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/{service}/{operation}")
                        .queryParam("serviceKey", serviceKey)
                        .queryParam("resultType", "json")
                        .queryParam("prptDivCd", PRPT_DIV_PUBLIC_AUCTION)
                        .queryParam("pvctTrgtYn", PVCT_TRGT_YN_NO)
                        .queryParam("cltrUsgLclsCtgrId", CTGR_LCLS_REAL_ESTATE)
                        .queryParam("cltrUsgMclsCtgrId", CTGR_MCLS_APARTMENT)
                        .queryParam("pageNo", page)
                        .queryParam("numOfRows", numOfRows)
                        .build(SERVICE_RLST_LIST, OP_RLST_LIST)
                )
                .retrieve()
                .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                        response -> response.bodyToMono(String.class)
                                .flatMap(body -> Mono.error(new OnbidApiException(
                                        "온비드 API HTTP 오류: status=%d, body=%s".formatted(
                                                response.statusCode().value(), body)
                                )))
                )
                .bodyToMono(String.class)
                .block();

        return parseListResponse(responseBody);
    }

    /**
     * 물건 상세 조회 (차세대 getRlstDtlInf — 15157247).
     *
     * <p>응답 {@code body.items.item} 은 같은 cltrMngNo 의 <strong>모든 회차(pbctNsq) 배열</strong>이다.
     * (예: 회차 021~030 의 향후 매각 일정·최저입찰가 행렬). 호출자가 원하는 회차를 골라야 한다.</p>
     *
     * @param cltrMngNo 물건관리번호 (구 thngNo 자리)
     */
    public OnbidApiResponse<List<OnbidItemDetailRaw>> fetchItemDetail(String cltrMngNo) {
        log.debug("온비드(차세대) 상세 조회: cltrMngNo={}", cltrMngNo);

        String responseBody = webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/{service}/{operation}")
                        .queryParam("serviceKey", serviceKey)
                        .queryParam("resultType", "json")
                        .queryParam("cltrMngNo", cltrMngNo)
                        .build(SERVICE_RLST_DTL, OP_RLST_DETAIL)
                )
                .retrieve()
                .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                        response -> response.bodyToMono(String.class)
                                .flatMap(body -> Mono.error(new OnbidApiException(
                                        "온비드 API HTTP 오류: cltrMngNo=%s, status=%d".formatted(
                                                cltrMngNo, response.statusCode().value())
                                )))
                )
                .bodyToMono(String.class)
                .block();

        return parseDetailResponse(responseBody);
    }

    /**
     * 입찰결과 목록 조회 (차세대 getCltrBidRsltList — 15157252).
     *
     * <p>가이드 08 §1.2.3 기준 필수 파라미터:
     * <ul>
     *   <li>{@code cltrTypeCd}  = "0001" (부동산) — 클라이언트 내부 고정</li>
     *   <li>{@code prptDivCd}   — 재산유형코드 (콤마 구분 복수 가능, 예 "0007,0010,0005")</li>
     *   <li>{@code opbdDtStart} — 개찰일 시작 (yyyyMMdd)</li>
     *   <li>{@code opbdDtEnd}   — 개찰일 종료 (yyyyMMdd)</li>
     * </ul>
     * 줍줍은 부동산(10000)/아파트(10200) 카테고리 필터를 추가로 좁혀 호출한다.</p>
     *
     * @param page        1부터 시작하는 페이지 번호
     * @param numOfRows   페이지당 행 수
     * @param prptDivCd   재산유형코드 (콤마 구분 복수 가능, 예 "0007,0010,0005")
     * @param opbdDtStart 개찰일 시작 (yyyyMMdd)
     * @param opbdDtEnd   개찰일 종료 (yyyyMMdd)
     */
    public OnbidApiResponse<List<OnbidBidResultRaw>> fetchBidResultList(
            int page, int numOfRows,
            String prptDivCd, String opbdDtStart, String opbdDtEnd) {
        log.debug("온비드(차세대) 입찰결과 목록 조회: page={}, rows={}, prptDivCd={}, opbd={}~{}",
                page, numOfRows, prptDivCd, opbdDtStart, opbdDtEnd);

        String responseBody = webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/{service}/{operation}")
                        .queryParam("serviceKey", serviceKey)
                        .queryParam("resultType", "json")
                        .queryParam("cltrTypeCd", CLTR_TYPE_REAL_ESTATE)
                        .queryParam("prptDivCd", prptDivCd)
                        .queryParam("opbdDtStart", opbdDtStart)
                        .queryParam("opbdDtEnd", opbdDtEnd)
                        .queryParam("cltrUsgLclsCtgrId", CTGR_LCLS_REAL_ESTATE)
                        .queryParam("cltrUsgMclsCtgrId", CTGR_MCLS_APARTMENT)
                        .queryParam("pageNo", page)
                        .queryParam("numOfRows", numOfRows)
                        .build(SERVICE_BID_RSLT_LIST, OP_BID_RSLT_LIST)
                )
                .retrieve()
                .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                        response -> response.bodyToMono(String.class)
                                .flatMap(body -> Mono.error(new OnbidApiException(
                                        "온비드 API HTTP 오류: status=%d, body=%s".formatted(
                                                response.statusCode().value(), body)
                                )))
                )
                .bodyToMono(String.class)
                .block();

        return parseBidResultListResponse(responseBody);
    }

    /**
     * 입찰결과 상세 조회 (차세대 getCltrBidRsltDtl — 15157254).
     *
     * @param cltrMngNo 물건관리번호
     */
    public OnbidApiResponse<OnbidBidResultDetailRaw> fetchBidResultDetail(String cltrMngNo) {
        log.debug("온비드(차세대) 입찰결과 상세 조회: cltrMngNo={}", cltrMngNo);

        String responseBody = webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/{service}/{operation}")
                        .queryParam("serviceKey", serviceKey)
                        .queryParam("resultType", "json")
                        .queryParam("cltrMngNo", cltrMngNo)
                        .build(SERVICE_BID_RSLT_DTL, OP_BID_RSLT_DETAIL)
                )
                .retrieve()
                .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                        response -> response.bodyToMono(String.class)
                                .flatMap(body -> Mono.error(new OnbidApiException(
                                        "온비드 API HTTP 오류: cltrMngNo=%s, status=%d".formatted(
                                                cltrMngNo, response.statusCode().value())
                                )))
                )
                .bodyToMono(String.class)
                .block();

        return parseBidResultDetailResponse(responseBody);
    }

    // ----------------------------------------------------------------
    // Private helpers
    // ----------------------------------------------------------------

    private OnbidApiResponse<List<OnbidItemRaw>> parseListResponse(String body) {
        try {
            TypeReference<OnbidApiResponse<List<OnbidItemRaw>>> typeRef =
                    new TypeReference<>() {};
            OnbidApiResponse<List<OnbidItemRaw>> response = objectMapper.readValue(body, typeRef);
            validateResponse(response);
            return response;
        } catch (OnbidApiException e) {
            throw e;
        } catch (Exception e) {
            throw new OnbidApiException("온비드 목록 응답 역직렬화 실패: " + e.getMessage(), e);
        }
    }

    private OnbidApiResponse<List<OnbidItemDetailRaw>> parseDetailResponse(String body) {
        try {
            // 차세대 상세 응답: body.items.item 이 같은 cltrMngNo 의 모든 회차 배열.
            TypeReference<OnbidApiResponse<List<OnbidItemDetailRaw>>> typeRef =
                    new TypeReference<>() {};
            OnbidApiResponse<List<OnbidItemDetailRaw>> response = objectMapper.readValue(body, typeRef);
            validateResponse(response);
            return response;
        } catch (OnbidApiException e) {
            throw e;
        } catch (Exception e) {
            throw new OnbidApiException("온비드 상세 응답 역직렬화 실패: " + e.getMessage(), e);
        }
    }

    private OnbidApiResponse<List<OnbidBidResultRaw>> parseBidResultListResponse(String body) {
        try {
            TypeReference<OnbidApiResponse<List<OnbidBidResultRaw>>> typeRef =
                    new TypeReference<>() {};
            OnbidApiResponse<List<OnbidBidResultRaw>> response = objectMapper.readValue(body, typeRef);
            validateResponse(response);
            return response;
        } catch (OnbidApiException e) {
            throw e;
        } catch (Exception e) {
            throw new OnbidApiException("온비드 입찰결과 목록 응답 역직렬화 실패: " + e.getMessage(), e);
        }
    }

    private OnbidApiResponse<OnbidBidResultDetailRaw> parseBidResultDetailResponse(String body) {
        try {
            TypeReference<OnbidApiResponse<OnbidBidResultDetailRaw>> typeRef =
                    new TypeReference<>() {};
            OnbidApiResponse<OnbidBidResultDetailRaw> response = objectMapper.readValue(body, typeRef);
            validateResponse(response);
            return response;
        } catch (OnbidApiException e) {
            throw e;
        } catch (Exception e) {
            throw new OnbidApiException("온비드 입찰결과 상세 응답 역직렬화 실패: " + e.getMessage(), e);
        }
    }

    private void validateResponse(OnbidApiResponse<?> response) {
        if (!response.isSuccess()) {
            OnbidApiResponse.Header header = response.getHeader();
            String resultCode = header != null ? header.getResultCode() : "UNKNOWN";
            String resultMsg  = header != null ? header.getResultMsg()  : "UNKNOWN";
            // 온비드는 비공개/말소 매물에 대해 본문 없이 헤더만 반환 → 영구 결손으로 간주.
            // HTTP 429/5xx 는 별도 onStatus 핸들러가 transient OnbidApiException 으로 변환하므로
            // 여기 도달하면 본문 응답 + 비정상 resultCode 상황뿐.
            throw OnbidApiException.permanent(
                    "온비드 API 오류 응답: resultCode=%s, resultMsg=%s".formatted(resultCode, resultMsg)
            );
        }
    }
}
