# 온비드 API 상세 스펙 (차세대)

> 2026-04-25 차세대 API로 전환. 구 `OnbidThngInfoInqireSvc` 계열은 폐기. 본 문서는 차세대 5개 API(15157207/15157216/15157247/15157252/15157254) 기준으로 작성.

## 차세대 데이터셋 목록 (data.go.kr)

| ID | 제목 | 오퍼레이션 | 용도 |
|---|---|---|---|
| 15157207 | 차세대 부동산 물건목록 | `getRlstCltrList` | 아파트 공매 목록 (필수) |
| 15157247 | 차세대 부동산 물건상세 | `getRlstDtlInf` | 물건 상세 정보 |
| 15157252 | 차세대 물건 입찰결과목록 | `getCltrBidRsltList` | 낙찰가율 통계 |
| 15157254 | 차세대 물건 입찰결과상세 | `getCltrBidRsltDtl` | 낙찰 이력 상세 |
| 15157216 | 차세대 공고목록 (선택) | `getPbancList` | 공고 단위 조회 |

Base URL: `https://apis.data.go.kr/B010003`
Endpoint pattern: `{base}/{ServiceName}/{operation}?serviceKey=...&resultType=json&...`

> ⚠️ 응답유형 파라미터는 **`resultType`** (`type` 아님). 공식 활용가이드 §1.2.3 명시.

| API | Service path | 비고 |
|---|---|---|
| 15157207 list | `OnbidRlstListSrvc2` | ✅ 확정 |
| 15157247 detail | `OnbidRlstDtlSrvc2` | ✅ 확정 (가이드 04) |
| 15157252 bid result list | `OnbidCltrBidRsltListSrvc2` | ✅ 확정 (가이드 08) |
| 15157254 bid result detail | `OnbidCltrBidRsltDtlSrvc2` | ✅ 확정 (가이드 09) |

---

## ★ 차세대에서 바뀐 핵심 사항

1. **응답 wrapper 구조 변경** — 구버전: `response.header / response.body`. 차세대: 최상위 `header / body` (외곽 `response` 사라짐).
2. **숫자 필드는 진짜 number 타입** — 구는 모두 String. 차세대는 금액/면적/회차/비율 등이 number. Jackson이 Long/Integer로 직접 받음.
3. **페이징 메타(`totalCount`,`numOfRows`,`pageNo`)는 String** — 응답 schema상 string. 파싱 처리 필요.
4. **PK 후보 두 개** — `cltrMngNo`(string, 물건관리번호) vs `onbidCltrno`(number, 온비드물건번호). 일단 `cltrMngNo` 를 stable PK 로 가정. 상세/입찰결과 API 의 요청 파라미터 보고 최종 확정.
5. **주소 표기 변경** — 구 `ADDR`(전체 주소) 대신, 차세대 list 응답엔 `lctnSdnm`/`lctnSggnm`/`lctnEmdNm` (시도/시군구/읍면동) 만 옴. 전체 주소는 상세 API 에서 확인 예정.
6. **카테고리 3계층 분리** — 구 `CTGR_FULL_NM`(부동산>아파트) → 차세대는 `cltrUsgLclsCtgrNm` + `cltrUsgMclsCtgrNm` + `cltrUsgSclsCtgrNm` 분리. 필터링용 ID는 `cltrUsgMclsCtgrId`(중분류, 아파트=10200 후보).

---

## 1. 부동산 물건목록 (`getRlstCltrList` — 15157207)

### 요청 파라미터

| 파라미터 | 의미 | 비고 |
|---|---|---|
| `serviceKey` | 인증키 (Decoding) | 필수 |
| `pageNo` | 페이지 번호 (1부터) | 필수 |
| `numOfRows` | 페이지당 행 수 | 권장 100 |
| `resultType` | 응답 포맷 | `json` 고정 (구 `type` 아님) |
| `cltrUsgMclsCtgrId` | 용도 중분류 ID (아파트=10200) | 아파트만 받기 |
| `dspsMthodCd` | 처분방식 코드 (공매=0001) | 선택 |
| `apslEvlAmtFrom` / `apslEvlAmtTo` | 감정가 범위 | 선택 |

### 응답 schema (data.go.kr 미리보기 기준)

```jsonc
{
  "header": {
    "resultMsg": "string",
    "resultCode": "string"   // "00" = 정상
  },
  "body": {
    "items": {
      "item": {              // 1건이면 Object, 다건이면 Array (Jackson ACCEPT_SINGLE_VALUE_AS_ARRAY)
        "cltrMngNo":               "string",   // 물건관리번호 (PK 후보)
        "onbidCltrno":             "number",   // 온비드물건번호
        "onbidPbancNo":            "number",   // 온비드공고번호
        "pbctNo":                  "number",   // 공매번호
        "pbctNsq":                 "string",
        "pbctsn":                  "string",
        "pbctCdtnNo":              "number",
        "prptDivCd":               "string",   // 자산구분 코드
        "prptDivNm":               "string",   // 자산구분 명
        "dspsMthodCd":             "string",   // 처분방식 코드 (공매/수의 등)
        "dspsMthodNm":             "string",
        "bidMthodCd":              "string",   // 입찰방식 코드
        "bidMthodNm":              "string",
        "bidDivCd":                "string",   // 입찰구분 코드
        "bidDivNm":                "string",
        "cptnMthodCd":             "string",   // 경합방식 코드
        "cptnMthodNm":             "string",
        "totalamtUnpcDivCd":       "string",   // 총액/단가 구분
        "totalamtUnpcDivNm":       "string",
        "pbctStatCd":              "string",   // 공고상태 코드 (구 THNG_ST_NM 자리)
        "pbctStatNm":              "string",   // 공고상태 명 (진행/유찰/낙찰/취소)

        "cltrUsgLclsCtgrId":       "string",   // 용도 대분류 ID
        "cltrUsgMclsCtgrId":       "string",   // 용도 중분류 ID (아파트=10200)
        "cltrUsgSclsCtgrId":       "string",   // 용도 소분류 ID
        "cltrUsgLclsCtgrNm":       "string",   // 용도 대분류 명 (부동산)
        "cltrUsgMclsCtgrNm":       "string",   // 용도 중분류 명 (아파트)
        "cltrUsgSclsCtgrNm":       "string",   // 용도 소분류 명

        "onbidCltrNm":             "string",   // 물건명
        "lctnSdnm":                "string",   // 시도명
        "lctnSggnm":               "string",   // 시군구명
        "lctnEmdNm":               "string",   // 읍면동명
        "ltnoPnu":                 "string",   // 지번 PNU 코드
        "rdnmPnu":                 "string",   // 도로명 PNU 코드

        "rqstOrgNm":               "string",   // 의뢰기관명
        "orgNm":                   "string",   // 기관명

        "cltrBidBgngDt":           "string",   // 입찰 시작일시
        "cltrBidEndDt":            "string",   // 입찰 종료일시
        "mdfcnDt":                 "string",   // 수정일시

        "apslEvlAmt":              "number",   // 감정평가액
        "frstBidPrc":              "number",   // 최초 입찰가
        "lowstBidPrcIndctCont":    "string",   // 최저입찰가 안내문구
        "apslPrcCtrsLowstBidRto":  "number",   // 감정가 대비 최저입찰가 비율 (낙찰가율 분석)
        "frstCtrsLowstBidPrcRto":  "number",   // 최초가 대비 최저가 비율 (회차 가늠)

        "landSqms":                "number",   // 토지 면적 (㎡)
        "bldSqms":                 "number",   // 건물 면적 (㎡)

        "usbdNft":                 "number",   // 입찰가능 회차
        "bidPrgnNft":              "number",   // 입찰진행 회차

        "thnlImgUrlAdr":           "string",   // 썸네일 URL
        "crtnYn":                  "string",
        "pvctTrgtYn":              "string",
        "batcBidYn":               "string",
        "alcYn":                   "string",
        "eltrGrprUseYn":           "string",   // 전자집행 사용여부
        "collbBidPsblYn":          "string",   // 공동입찰 가능여부
        "twtmGthrBidPsblYn":       "string",   // 동시집행 가능여부
        "subtBidPsblYn":           "string",   // 대리입찰 가능여부

        "rentMthodNm":             "string",
        "rentPerdCont":            "string",
        "dtbtRqrEdtmCont":         "string",
        "evcRsbyTrgtCont":         "string",
        "feeRate":                 "number"
      }
    },
    "totalCount": "string",
    "numOfRows": "string",
    "pageNo":    "string"
  }
}
```

### 구→차세대 필드 매핑 (목록)

| 의미 | 구 (String) | 차세대 |
|---|---|---|
| PK | `THNG_NO` | `cltrMngNo` (string) — 1차 / `onbidCltrno` (number) — 보조 |
| 공매번호 | `PLNM_NO` | `pbctNo` / `onbidPbancNo` (number) |
| 물건명 | `THNG_NM` | `onbidCltrNm` |
| 전체주소 | `ADDR` | (list 에 없음 — 상세에서 보강 또는 시도+시군구+읍면동 조합) |
| 시도/시군구/읍면동 | `SIDO`/`SGG`/`EMD` | `lctnSdnm`/`lctnSggnm`/`lctnEmdNm` |
| 감정가 | `APPRSL_AMT` (string) | `apslEvlAmt` (number) |
| 최저입찰가 | `MIN_BID_AMT` (string) | `frstBidPrc` (number) — 최초가 / `lowstBidPrcIndctCont` (string, 안내문) |
| 유찰횟수 | `FAIL_CNT` | 직접 필드 없음 — `bidPrgnNft` 또는 `frstCtrsLowstBidPrcRto` 로 추정 |
| 입찰시작/종료 | `BID_BGNG_DT`/`BID_CLSG_DT` | `cltrBidBgngDt`/`cltrBidEndDt` |
| 처분방식 | `DPSL_MTD_NM`/`DPSL_MTD_CD` | `dspsMthodNm`/`dspsMthodCd` |
| 상태 | `THNG_ST_NM` | `pbctStatNm` (진행/유찰/낙찰/취소 등) |
| 카테고리 | `CTGR_FULL_NM` | `cltrUsgLclsCtgrNm` + `cltrUsgMclsCtgrNm` + `cltrUsgSclsCtgrNm` |
| 신규 | — | `thnlImgUrlAdr`(썸네일), `landSqms`/`bldSqms`(면적), `apslPrcCtrsLowstBidRto`(낙찰률) |

---

## 2. 부동산 물건상세 (`getRlstDtlInf` — 15157247)

### 요청 파라미터 (가이드 04 기준)

| 파라미터 | 의미 | 비고 |
|---|---|---|
| `serviceKey` | 인증키 | 필수 |
| `resultType` | 응답 포맷 | `json` |
| `cltrMngNo` | 물건관리번호 | ✅ 키 파라미터 |

### 응답 schema 요점

상세는 list 응답에 있던 모든 식별자/카테고리/금액/면적/일정/플래그 필드를 그대로 포함하고, 다음 항목이 추가된다.

#### 추가 스칼라 필드

| 필드 | 의미 |
|---|---|
| `zadrNm` | 지번 주소 (소재지) |
| `cltrRadr` | 도로명 주소 |
| `locVntyPscdCont` | 위치 및 부근현황 |
| `icdlCdtnCont` | 부대조건 |
| `utlzPscdCont` | 이용현황 |
| `cltrEtcCont` | 기타 사항 |
| `dsplVldCont` | 처분가능여부 / 매각조건 안내 |
| `purrQlfcCont` | 매수자격 제한 |
| `pytnMtrsCont` | 유의사항 |
| `frstPbancYmd` | 최초공고일자 |
| `poto360DgrUrlList` | 360도 사진 URL (string — 단일/구분자) |
| `vdoUrlAdrList` | 동영상 URL |
| `lrmUrlAdrList` | 로드뷰/외부 링크 |
| `lmapUrlAdrList` | 지도 URL |

#### 추가 배열 필드 (각 객체 nested)

| 배열 | 핵심 필드 | 용도 |
|---|---|---|
| `sqmsList` | `clandCont`, `sqmsCont`, `pursAlcCont`, `dtlCltrNm` | 면적/지목 명세 |
| `apslEvlClgList` | `apslEvlOrgNm`, `apslApprNm`, `apslEvlYmd`, `apslEvlAmt`, `urlAdr` | 감정평가 내역 |
| `leasInfList` | `irstDivNm`, `cltrInprNm`, `bidGrteeAmt`, `mthrAmt`, `convGrteeAmt`, `cfmtnYmd`, `mvinYmd` | 임대차 정보 |
| `rgstPrmrInfList` | `inprStngAmt`, `irstDivNm`, `cltrInprNm`, `rgstYmd` | 등기부 권리 정보 |
| `dtbtRqrMtrsList` | `rgtRelCdNm`, `acpmPrptBondDclFlnm`, `stngYmd`, `bondDclrStngAmt`, `dtbtRqrYn`, `dtbtRqrYmd`, `dtbtRqrAmt`, `ersrPsblYn`, `etcCont` | 배분요구사항 |
| `ocpyRelList` | `ocpyRelCdNm`, `acpmPrptOcpyIrpsFlnm`, `ctrtYmd`, `mvinYmd`, `cfmtnYmd`, `acpmGrteeAmt`, `rntAmt`, `lsdPartCont` | 점유관계 |
| `papsInf` | `dlgtOrgNm`, `mngNo`, `pbancYmd`, `dtbtRqrEdtmYmd`, `pbctTdps`, `zadr`, `alcCont`, `pbctEspc`, `bidPerd`, `opbdYmd`, `dodispDudt`, `ersrExclRgtCont`, `sttyEbrVldCont`, `pytnMtrsCont`, `prcvYmd`, `etcSmryCont`, `szrPrptIndctCont` | 압류재산 정보 |
| `potoUrlList` | `urlAdr` | 사진 URL |
| `batcBidCltrClgList` | list와 동일한 카테고리/면적/감정가 + `cltrMngNo` | 일괄입찰 묶음 물건 |
| `crtnLstClgList` | `crtnYmd`, `crtnItemCont`, `bfmdfLstCont`, `afmdfLstCont` | 정정공고 이력 |

#### 주소 매핑

| 의미 | 차세대 |
|---|---|
| 도로명 주소 (1순위) | `cltrRadr` |
| 지번 주소 (2순위) | `zadrNm` |
| 시도/시군구/읍면동 (fallback) | `lctnSdnm`/`lctnSggnm`/`lctnEmdNm` |

#### 상세 요약(`gdsDetail`) 구성 (서비스 측에서 합성)

```
[위치] {locVntyPscdCont}
[이용] {utlzPscdCont}
[부대조건] {icdlCdtnCont}
[기타] {cltrEtcCont}
[매각조건] {dsplVldCont}
[매수자격] {purrQlfcCont}
[유의] {pytnMtrsCont}
```

DTO: `OnbidItemDetailRaw extends OnbidItemRaw` — list 필드는 상속, 위 추가 스칼라/배열만 본 클래스에 정의.

---

## 3. 물건 입찰결과목록 (`getCltrBidRsltList` — 15157252)

### 요청 파라미터 (가이드 08 §1.2.3 기준)

| 파라미터 | 의미 | 필수 |
|---|---|---|
| `serviceKey` | 인증키 | ✅ |
| `pageNo` / `numOfRows` | 페이징 | ✅ |
| `resultType` | 응답 포맷 (`json`) | ✅ |
| `cltrTypeCd` | 물건유형코드 (0001 부동산 / 0002 자동차 / 0003 동산) | ✅ |
| `prptDivCd` | 재산유형코드 — 콤마 구분 복수 가능 (0007 압류 / 0010 국유 / 0005 기타일반 / 0002 공유 / 0003 금융권담보 / 0006 유입 / 0008 수탁 / 0011 공공개발 / 0013 파산) | ✅ |
| `opbdDtStart` / `opbdDtEnd` | 개찰일 범위 (yyyyMMdd) | ✅ |
| `bidDivCd` | 입찰구분코드 (0001 인터넷 / 0002 현장) | 선택 |
| `dspsMthodCd` | 처분방식코드 (0001 매각 / 0002 임대) | 선택 |
| `cltrUsgLclsCtgrId` / `MclsCtgrId` / `SclsCtgrId` | 용도 분류 ID — 줍줍은 10000/10200 적용 | 선택 |
| `pbctStatCd` | 입찰결과 코드 (0010 낙찰 / 0011 유찰 / 0012 취소 등) | 선택 |
| `apslEvlAmtStart` / `apslEvlAmtEnd` | 감정가 범위 | 선택 |

> ℹ️ **V2.0 변경**: `dspsMthodCd`/`bidDivCd` 필수 → 선택. `pbctStatCd` 코드값: 개찰중 0004 → 0006.
> ℹ️ **V2.1 변경**: 응답 필드 `scfbAmt` 데이터타입 NUMBER → VARCHAR (복수 낙찰자 시 파이프 `|` 구분).

### 응답 schema 요점

부동산 외에 자동차도 같은 엔드포인트로 나올 수 있어 자동차 필드(`cltrMkrNm`, `carMdlNm`, `yrmdl`, `drvDstc`, `fuelCont`, `dsvlm`)도 포함된다. 줍줍은 `cltrUsgMclsCtgrId=10200` 으로 필터링한 부동산 결과만 사용.

#### 핵심 필드

| 필드 | 의미 |
|---|---|
| `cltrMngNo` | 물건관리번호 (PK — list/detail과 동일 키) |
| `pbctStatCd`/`pbctStatNm` | 결과 상태 (낙찰/유찰/취소 등) |
| `apslEvlAmt` | 감정평가액 (NUMBER) |
| `scfbAmt` | 낙찰가 (성공 시) — **V2.1 부터 VARCHAR**. 복수 낙찰 시 파이프 `|` 구분, DB 저장 시 첫 segment만 Long 변환. |
| `apslPrcCtrsScfbPrcRto` | **감정가 대비 낙찰가율 (%)** — 핵심 통계 지표 |
| `lowstBidCtrsScfbPrcRto` | 최저가 대비 낙찰가율 (%) |
| `apslPrcCtrsLowstBidRto` | 감정가 대비 최저입찰가 비율 |
| `frstCtrsLowstBidPrcRto` | 최초가 대비 최저가 비율 (회차 가늠) |
| `vldBddrNope` | 유효 입찰자 수 |
| `nfctBddrNope` | 무효 입찰자 수 |
| `cltrOpbdDt` | 개찰일시 |
| `feeRate` | 수수료율 |

DTO: `OnbidBidResultRaw` — 단독 클래스(list와 detail이 별도 schema이므로 inheritance 시작점).

---

## 4. 물건 입찰결과상세 (`getCltrBidRsltDtl` — 15157254)

### 요청 파라미터 (가이드 09 기준)

| 파라미터 | 의미 | 비고 |
|---|---|---|
| `serviceKey` | 인증키 | 필수 |
| `resultType` | `json` | 필수 |
| `cltrMngNo` | 물건관리번호 | ✅ 키 파라미터 |

### 응답 schema 요점

list(15157252) 의 모든 필드를 포함하고, 다음 공고/입찰진행 상세 필드가 추가된다.

| 추가 필드 | 의미 |
|---|---|
| `pbancMngNo` | 공고관리번호 |
| `onbidPbancNm` | 공고명 |
| `orgNm` | 의뢰기관명 |
| `bidMthodCd`/`bidMthodNm` | 입찰방식 |
| `cptnMthodCd`/`cptnMthodNm` | 경합방식 |
| `totalamtUnpcDivCd`/`totalamtUnpcDivNm` | 총액/단가 구분 |
| `pbctTdpsCont` | 입찰참가서류 안내 |
| `bidDivCd`/`bidDivNm` | 입찰구분 |
| `bidAmtClgCont` | 입찰금액 내역 |
| `usbdNft` | 입찰가능 회차 |
| `cltrBidBgngDt`/`cltrBidEndDt` | 입찰 시작/종료 일시 |
| `opbdBgngDt`/`opbdCmptnDt` | 개찰 시작/완료 일시 |
| `afsbRtrcnRsnCont` | 사후 취하 사유 |
| `rtrcnRsnCont` | 취하 사유 |

DTO: `OnbidBidResultDetailRaw extends OnbidBidResultRaw` — list 필드는 상속, 위 추가 필드만 정의.

---

## 공통 응답 DTO 가이드

```java
@Getter @NoArgsConstructor
public class OnbidApiResponse<T> {
    private Header header;     // 차세대: 최상위 (구버전 response.header 와 다름)
    private Body<T> body;

    public boolean isSuccess() {
        return header != null && "00".equals(header.getResultCode());
    }

    @Getter @NoArgsConstructor
    public static class Header {
        private String resultCode;
        private String resultMsg;
    }

    @Getter @NoArgsConstructor
    public static class Body<T> {
        private Items<T> items;
        // 페이징 메타가 string 으로 옴 → 정수 변환 필요
        private String totalCount;
        private String numOfRows;
        private String pageNo;
    }

    @Getter @NoArgsConstructor
    public static class Items<T> {
        private T item;        // 1건=Object, 다건=Array → ACCEPT_SINGLE_VALUE_AS_ARRAY
    }
}
```

### Jackson 설정 (필수)
```java
mapper.enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY);
mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
```

---

## 아파트 핵심 코드값

```
cltrTypeCd        = 0001       (부동산 — bid result list 필수)
cltrUsgLclsCtgrId = 10000      (부동산 대분류)
cltrUsgMclsCtgrId = 10200      (아파트 중분류)
dspsMthodCd       = 0001       (매각, 0002 임대 — 선택 필터)
prptDivCd         = 0007       (압류재산 — bid result list 에서 콤마 구분 복수 가능)
apslEvlAmtStart   = 100000000  (1억)
apslEvlAmtEnd     = 300000000  (3억)
```
