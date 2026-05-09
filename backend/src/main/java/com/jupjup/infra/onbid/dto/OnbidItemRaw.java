package com.jupjup.infra.onbid.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 차세대 온비드 {@code getRlstCltrList} (15157207) 응답의 단일 물건 원시 DTO.
 *
 * <p>구 API 와 달리 금액/면적/회차/비율 등 숫자 필드가 진짜 number 타입으로 내려오므로
 * Jackson 이 Long/Integer/BigDecimal 로 직접 매핑한다. (구버전엔 모두 String 이었음)</p>
 *
 * <p>JSON 필드명이 camelCase 라 {@code @JsonProperty} 없이 자동 매핑.</p>
 *
 * <p>필드명 매핑/추가 신규 필드 정의는 {@code docs/onbid-api-spec.md} 참조.</p>
 */
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OnbidItemRaw {

    // ── 식별자 ───────────────────────────────────────────────
    /** 물건관리번호 (PK 후보 1 — 상세/입찰결과 호출 키 확정 시 재검토) */
    private String cltrMngNo;

    /** 온비드물건번호 (PK 후보 2) */
    private Long onbidCltrno;

    /** 온비드공고번호 */
    private Long onbidPbancNo;

    /** 공매번호 */
    private Long pbctNo;

    /** 공매조건번호 — 온비드 deep link(`pbctCdtnNo`) 합성에 필요. */
    private Long pbctCdtnNo;

    /** 재산구분코드 (0007=압류재산, 0005=기타일반재산) — deep link `cltrPrptDivCd` 합성에 필요. */
    private String prptDivCd;

    // ── 물건 기본 정보 ─────────────────────────────────────
    /** 물건명 */
    private String onbidCltrNm;

    /** 시도명 */
    private String lctnSdnm;

    /** 시군구명 */
    private String lctnSggnm;

    /** 읍면동명 */
    private String lctnEmdNm;

    /** 지번 PNU */
    private String ltnoPnu;

    /** 도로명 PNU */
    private String rdnmPnu;

    // ── 카테고리 (3계층) ────────────────────────────────────
    private String cltrUsgLclsCtgrId;
    private String cltrUsgMclsCtgrId;
    private String cltrUsgSclsCtgrId;
    private String cltrUsgLclsCtgrNm;
    private String cltrUsgMclsCtgrNm;
    private String cltrUsgSclsCtgrNm;

    // ── 처분/입찰/상태 ───────────────────────────────────
    /** 처분방식 코드 (공매 등) */
    private String dspsMthodCd;
    private String dspsMthodNm;

    /** 입찰방식 코드 */
    private String bidMthodCd;
    private String bidMthodNm;

    /** 공고 상태 코드/명 (진행/유찰/낙찰/취소) — 구 THNG_ST_NM 자리 */
    private String pbctStatCd;
    private String pbctStatNm;

    // ── 일정 ─────────────────────────────────────────────
    /** 입찰 시작일시 */
    private String cltrBidBgngDt;

    /** 입찰 종료일시 */
    private String cltrBidEndDt;

    /** 수정일시 */
    private String mdfcnDt;

    // ── 금액 / 비율 ───────────────────────────────────────
    /** 감정평가액 */
    private Long apslEvlAmt;

    /** 최초 입찰가 */
    private Long frstBidPrc;

    /** 최저입찰가 안내문구 (텍스트) */
    private String lowstBidPrcIndctCont;

    /** 감정가 대비 최저입찰가 비율 (%) */
    private BigDecimal apslPrcCtrsLowstBidRto;

    /** 최초가 대비 최저가 비율 (%) — 유찰 회차 가늠 */
    private BigDecimal frstCtrsLowstBidPrcRto;

    /** 수수료율 */
    private BigDecimal feeRate;

    // ── 면적 / 회차 ──────────────────────────────────────
    /** 토지 면적 (㎡) */
    private BigDecimal landSqms;

    /** 건물 면적 (㎡) */
    private BigDecimal bldSqms;

    /** 입찰가능 회차 */
    private Integer usbdNft;

    /** 입찰진행 회차 */
    private Integer bidPrgnNft;

    // ── 부가 ─────────────────────────────────────────────
    /** 썸네일 URL */
    private String thnlImgUrlAdr;

    /** 의뢰기관명 */
    private String rqstOrgNm;

    /** 기관명 */
    private String orgNm;
}
