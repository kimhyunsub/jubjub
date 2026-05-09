package com.jupjup.infra.onbid.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 차세대 온비드 {@code getRlstDtlInf} (15157247) 응답의 단일 물건 상세 원시 DTO.
 *
 * <p>{@link OnbidItemRaw}(list 응답)의 모든 스칼라 필드를 상속받고, detail-only 필드와
 * 9개 중첩 리스트(면적/감정평가/임차/등기/배당/점유/공고서/사진/정정 등)를 추가로 포함한다.</p>
 *
 * <p>대부분의 중첩 객체는 detail 단건 응답에서만 의미를 가짐. 필드 매핑 가이드는
 * {@code docs/onbid-api-spec.md} 의 detail 섹션 참조.</p>
 */
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OnbidItemDetailRaw extends OnbidItemRaw {

    // ── detail 전용 주소/공고/조건 ───────────────────────────
    /** 지번주소명 */
    private String zadrNm;

    /** 도로명주소 (가장 신뢰도 높은 풀 텍스트 주소) */
    private String cltrRadr;

    /** 입지조건 안내 */
    private String locVntyPscdCont;

    /** 인접조건 안내 */
    private String icdlCdtnCont;

    /** 용도/이용현황 안내 */
    private String utlzPscdCont;

    /** 기타 안내사항 */
    private String cltrEtcCont;

    /** 공시지가/공시가액 안내 */
    private String dsplVldCont;

    /** 매수자격 안내 */
    private String purrQlfcCont;

    /** 유의사항 (배당요구 등) */
    private String pytnMtrsCont;

    /** 최초 공고일자 */
    private String frstPbancYmd;

    // ── 미디어 URL ────────────────────────────────────────
    /** 360도 사진 URL — schema 상 string 단일값. 추후 array 로 바뀌면 재정의 필요 */
    private String poto360DgrUrlList;
    private String vdoUrlAdrList;
    private String lrmUrlAdrList;
    private String lmapUrlAdrList;

    // ── 중첩 리스트 ───────────────────────────────────────
    private List<Sqms> sqmsList;
    private List<ApslEvlClg> apslEvlClgList;
    private List<LeasInf> leasInfList;
    private List<RgstPrmrInf> rgstPrmrInfList;
    private List<DtbtRqrMtrs> dtbtRqrMtrsList;
    private List<OcpyRel> ocpyRelList;
    private List<PapsInf> papsInf;
    private List<PotoUrl> potoUrlList;
    private List<BatcBidCltrClg> batcBidCltrClgList;
    private List<CrtnLstClg> crtnLstClgList;

    // ----------------------------------------------------------------
    // Nested DTOs
    // ----------------------------------------------------------------

    /** 면적 상세 (토지/건물별) */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Sqms {
        private String clandCont;   // 지목/구분
        private String sqmsCont;    // 면적 텍스트
        private String pursAlcCont; // 지분 안내
        private String dtlCltrNm;   // 상세 물건명
    }

    /** 감정평가 이력 */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ApslEvlClg {
        private String apslEvlOrgNm;  // 감정평가기관명
        private String apslApprNm;    // 감정평가사
        private String apslEvlYmd;    // 평가일자
        private Long   apslEvlAmt;    // 감정평가액
        private String urlAdr;        // 감정평가서 URL
    }

    /** 임차/임대 정보 */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class LeasInf {
        private String irstDivNm;     // 권리구분
        private String cltrInprNm;    // 임차인명
        private Long   bidGrteeAmt;   // 보증금
        private Long   mthrAmt;       // 월세
        private Long   convGrteeAmt;  // 환산보증금
        private String cfmtnYmd;      // 확정일자
        private String mvinYmd;       // 전입일자
    }

    /** 등기 권리 정보 */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RgstPrmrInf {
        private Long   inprStngAmt;   // 설정금액
        private String irstDivNm;     // 권리종류
        private String cltrInprNm;    // 권리자
        private String rgstYmd;       // 등기일자
    }

    /** 배당요구 정보 */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DtbtRqrMtrs {
        private String rgtRelCdNm;
        private String acpmPrptBondDclFlnm;
        private String stngYmd;
        private Long   bondDclrStngAmt;
        private String dtbtRqrYn;
        private String dtbtRqrYmd;
        private Long   dtbtRqrAmt;
        private String ersrPsblYn;
        private String etcCont;
    }

    /** 점유관계 */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OcpyRel {
        private String ocpyRelCdNm;            // 점유관계
        private String acpmPrptOcpyIrpsFlnm;   // 점유자
        private String ctrtYmd;                // 계약일
        private String mvinYmd;                // 입주일
        private String cfmtnYmd;               // 확정일자
        private Long   acpmGrteeAmt;           // 보증금
        private Long   rntAmt;                 // 임차료
        private String lsdPartCont;            // 점유부분
    }

    /** 공고서 정보 */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PapsInf {
        private String dlgtOrgNm;
        private String mngNo;
        private String pbancYmd;
        private String dtbtRqrEdtmYmd;
        private String pbctTdps;
        private String zadr;
        private String alcCont;
        private String pbctEspc;
        private String bidPerd;
        private String opbdYmd;
        private String dodispDudt;
        private String ersrExclRgtCont;
        private String sttyEbrVldCont;
        private String pytnMtrsCont;
        private String prcvYmd;
        private String etcSmryCont;
        private String szrPrptIndctCont;
    }

    /** 사진 URL */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PotoUrl {
        private String urlAdr;
    }

    /** 일괄입찰 묶음 물건 */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BatcBidCltrClg {
        private String     cltrMngNo;
        private String     dspsMthodCd;
        private String     dspsMthodNm;
        private String     cltrUsgLclsCtgrId;
        private String     cltrUsgMclsCtgrId;
        private String     cltrUsgSclsCtgrId;
        private String     cltrUsgLclsCtgrNm;
        private String     cltrUsgMclsCtgrNm;
        private String     cltrUsgSclsCtgrNm;
        private String     onbidCltrNm;
        private Integer    usbdNft;
        private BigDecimal landSqms;
        private BigDecimal bldSqms;
        private Long       apslEvlAmt;
        private String     prptDivCd;
        private String     prptDivNm;
    }

    /** 정정 이력 */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CrtnLstClg {
        private String crtnYmd;
        private String crtnItemCont;
        private String bfmdfLstCont;
        private String afmdfLstCont;
    }
}
