package com.jupjup.infra.onbid.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 차세대 온비드 {@code getCltrBidRsltDtl} (15157254) 응답의 입찰결과 상세 원시 DTO.
 *
 * <p>{@link OnbidBidResultRaw}(목록)의 모든 필드를 상속받고, 공고/입찰진행 상세 필드를 추가한다.</p>
 *
 * <p>호출 메서드는 Phase 2 에서 추가 예정 — 현재는 DTO 만 정의.</p>
 */
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OnbidBidResultDetailRaw extends OnbidBidResultRaw {

    /** 공고관리번호 */
    private String pbancMngNo;

    /** 공고명 */
    private String onbidPbancNm;

    /** 의뢰기관명 */
    private String orgNm;

    private String bidMthodCd;
    private String bidMthodNm;
    private String cptnMthodCd;
    private String cptnMthodNm;
    private String totalamtUnpcDivCd;
    private String totalamtUnpcDivNm;

    /** 입찰참가서류 안내 */
    private String pbctTdpsCont;

    private String bidDivCd;
    private String bidDivNm;

    /** 입찰금액 내역 */
    private String bidAmtClgCont;

    /** 입찰가능 회차 */
    private Integer usbdNft;

    private String cltrBidBgngDt;
    private String cltrBidEndDt;
    /** 개찰 시작 일시 */
    private String opbdBgngDt;
    /** 개찰 완료 일시 */
    private String opbdCmptnDt;

    /** 사후 취하 사유 */
    private String afsbRtrcnRsnCont;

    /** 취하 사유 */
    private String rtrcnRsnCont;
}
