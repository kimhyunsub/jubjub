package com.jupjup.infra.onbid.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 차세대 온비드 {@code getCltrBidRsltList} (15157252) 응답의 단일 입찰결과 원시 DTO.
 *
 * <p>아파트 외 자동차 등 다양한 자산이 섞일 수 있어 {@code carMdlNm} 등 자동차 필드도 포함되나,
 * 줍줍 서비스 범위에서는 부동산(아파트) 항목만 의미가 있다.</p>
 *
 * <p>호출 메서드는 Phase 2 ({@code ItemCollectService.collectBidHistory}) 에서 추가 예정 — 현재는 DTO 만 정의.</p>
 */
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OnbidBidResultRaw {

    // ── 식별자 ──
    private String cltrMngNo;
    private Long onbidCltrno;
    private Long onbidPbancNo;
    private Long pbctNo;
    private Long pbctCdtnNo;
    private String pbctNsq;
    private String pbctsn;

    // ── 자산 / 카테고리 ──
    private String prptDivCd;
    private String prptDivNm;
    private String dspsMthodCd;
    private String dspsMthodNm;
    private String cltrUsgLclsCtgrId;
    private String cltrUsgMclsCtgrId;
    private String cltrUsgSclsCtgrId;
    private String cltrUsgLclsCtgrNm;
    private String cltrUsgMclsCtgrNm;
    private String cltrUsgSclsCtgrNm;
    private String onbidCltrNm;

    // ── 면적 (부동산) ──
    private BigDecimal landSqms;
    private BigDecimal bldSqms;

    // ── 자동차 (해당 시) ──
    private String cltrMkrNm;
    private String carMdlNm;
    private String yrmdl;
    private Integer drvDstc;
    private String fuelCont;
    private Integer dsvlm;

    // ── 금액 / 비율 ──
    private Long apslEvlAmt;
    private String lowstBidPrcIndctCont;
    private BigDecimal apslPrcCtrsLowstBidRto;
    private BigDecimal frstCtrsLowstBidPrcRto;
    /** 감정가 대비 낙찰가율 (%) — 통계 핵심 */
    private BigDecimal apslPrcCtrsScfbPrcRto;
    /** 최저가 대비 낙찰가율 (%) */
    private BigDecimal lowstBidCtrsScfbPrcRto;
    /**
     * 낙찰가 (성공 시).
     *
     * <p><strong>V2.1 spec change:</strong> 데이터타입이 NUMBER → VARCHAR 로 바뀜.
     * 복수 낙찰자가 존재하는 입찰에서 파이프({@code |}) 구분으로 여러 값이 들어올 수 있다
     * (가이드 08 서비스이력 참조). DB 저장 시에는 첫 segment 만 Long 으로 변환해 사용한다.</p>
     */
    private String scfbAmt;
    private BigDecimal feeRate;

    // ── 결과 / 일정 ──
    private String pbctStatCd;
    private String pbctStatNm;
    /** 유효 입찰자 수 */
    private Integer vldBddrNope;
    /** 무효 입찰자 수 */
    private Integer nfctBddrNope;
    /** 개찰일시 */
    private String cltrOpbdDt;
}
