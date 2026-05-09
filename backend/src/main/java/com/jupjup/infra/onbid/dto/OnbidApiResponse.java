package com.jupjup.infra.onbid.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 차세대 온비드 OpenAPI 공통 응답 래퍼.
 *
 * <p>구 API 와 달리 외곽 {@code response} 래퍼가 사라지고, 최상위에 {@code header}/{@code body} 가 위치한다.
 * 페이징 메타({@code totalCount}/{@code numOfRows}/{@code pageNo})도 차세대에선 String 으로 내려옴.</p>
 *
 * <p>API 특성:
 * <ul>
 *   <li>목록: {@code body.items.item} → 1건이면 Object, 2건 이상이면 Array</li>
 *   <li>상세: {@code body.items.item} → 단일 Object</li>
 *   <li>Jackson {@code ACCEPT_SINGLE_VALUE_AS_ARRAY} 설정으로 목록 역직렬화 통일</li>
 * </ul>
 * </p>
 *
 * @param <T> items.item 의 타입 (목록: {@code List<OnbidItemRaw>}, 상세: {@code OnbidItemDetailRaw})
 */
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OnbidApiResponse<T> {

    private Header header;
    private Body<T> body;

    public boolean isSuccess() {
        return header != null && "00".equals(header.resultCode);
    }

    public T getItem() {
        if (body == null || body.items == null) return null;
        return body.items.item;
    }

    public int getTotalCount() {
        return parseIntSafe(body == null ? null : body.totalCount);
    }

    public int getPageNo() {
        return parseIntSafe(body == null ? null : body.pageNo);
    }

    public int getNumOfRows() {
        return parseIntSafe(body == null ? null : body.numOfRows);
    }

    private static int parseIntSafe(String value) {
        if (value == null || value.isBlank()) return 0;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ----------------------------------------------------------------
    // Inner classes
    // ----------------------------------------------------------------

    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Header {
        private String resultCode;
        private String resultMsg;
    }

    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Body<T> {
        private Items<T> items;
        private String totalCount;
        private String numOfRows;
        private String pageNo;
    }

    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Items<T> {
        private T item;
    }
}
