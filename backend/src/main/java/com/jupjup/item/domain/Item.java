package com.jupjup.item.domain;

import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.infra.onbid.dto.OnbidItemRaw;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 공매 물건 엔티티.
 * 스케줄러가 온비드에서 수집하여 저장하는 핵심 도메인.
 * Controller 로 직접 반환 금지 — 반드시 DTO 변환 후 사용.
 */
@Entity
@Table(name = "item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {

    private static final DateTimeFormatter ONBID_DATE_FMT     = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter ONBID_DATETIME_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final ZoneId SEOUL_ZONE = ZoneId.of("Asia/Seoul");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "thng_no", nullable = false, unique = true, length = 50)
    private String thngNo;

    @Column(name = "plnm_no", length = 50)
    private String plnmNo;

    /** 온비드 deep link `onbidCltrno` 식별자. raw 응답의 onbidCltrno. */
    @Column(name = "onbid_cltrno")
    private Long onbidCltrno;

    /** 온비드 deep link `pbctNo` 식별자. */
    @Column(name = "pbct_no")
    private Long pbctNo;

    /** 온비드 deep link `pbctCdtnNo` 식별자 — 회차 미생성 매물도 응답에 포함됨. */
    @Column(name = "pbct_cdtn_no")
    private Long pbctCdtnNo;

    /** 온비드 deep link `cltrPrptDivCd` 식별자 (0007=압류재산, 0005=기타일반재산). */
    @Column(name = "prpt_div_cd", length = 10)
    private String prptDivCd;

    @Column(name = "sido", length = 50)
    private String sido;

    @Column(name = "sigungu", length = 50)
    private String sigungu;

    @Column(name = "eup_myun_dong", length = 50)
    private String eupMyunDong;

    @Column(name = "item_name", length = 200)
    private String itemName;

    @Column(name = "item_address", length = 300)
    private String itemAddress;

    @Column(name = "appraisal_price")
    private Long appraisalPrice;

    @Column(name = "min_bid_price")
    private Long minBidPrice;

    @Column(name = "fail_count", columnDefinition = "INTEGER DEFAULT 0")
    private Integer failCount = 0;

    @Column(name = "reduction_rate", precision = 5, scale = 2)
    private BigDecimal reductionRate;

    @Column(name = "bid_start_dt")
    private Instant bidStartDt;

    @Column(name = "bid_end_dt")
    private Instant bidEndDt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20, columnDefinition = "VARCHAR(20) DEFAULT 'ACTIVE'")
    private ItemStatus status = ItemStatus.ACTIVE;

    @Column(name = "dpsl_mtd_cd", length = 10)
    private String dpslMtdCd;

    @Column(name = "detail_collected", columnDefinition = "BOOLEAN DEFAULT FALSE")
    private Boolean detailCollected = false;

    @Column(name = "detail_collected_at")
    private Instant detailCollectedAt;

    @Column(name = "gds_detail", columnDefinition = "TEXT")
    private String gdsDetail;

    @Column(name = "rights_summary", columnDefinition = "TEXT")
    private String rightsSummary;

    /**
     * 상세 raw JSON — 차세대 detail API ({@code getRlstDtlInf}) 응답을 그대로 보관.
     * {@code /items/{thngNo}/rights} 등 상세 응답을 빠르게 노출할 수 있는 source-of-truth.
     * detail 미수집 상태에서는 null.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail_json", columnDefinition = "jsonb")
    private OnbidItemDetailRaw detailJson;

    @Column(name = "cached_at", nullable = false)
    private Instant cachedAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "created_at")
    private Instant createdAt;

    // thumbnailUrl 은 detail_json 에서 파생되므로 별도 컬럼 없음.
    // 현재 MVP 범위에서는 null 반환.

    // ----------------------------------------------------------------
    // Factory methods
    // ----------------------------------------------------------------

    /**
     * 차세대 온비드 목록 응답 raw DTO 로부터 신규 Item 생성.
     * status = ACTIVE, detailCollected = false 로 초기화.
     */
    public static Item fromRaw(OnbidItemRaw raw) {
        Item item = new Item();
        applyRawList(item, raw);
        item.detailCollected = false;
        Instant now = Instant.now();
        item.cachedAt = now;
        item.createdAt = now;
        item.updatedAt = now;
        return item;
    }

    // ----------------------------------------------------------------
    // Update methods (for upsert)
    // ----------------------------------------------------------------

    /**
     * 기존 Item을 차세대 온비드 목록 응답으로 업데이트.
     * thngNo, createdAt 은 변경하지 않는다.
     */
    public void updateFromRaw(OnbidItemRaw raw) {
        applyRawList(this, raw);
        this.cachedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 입찰결과 수집 결과로 상태만 갱신할 때 사용.
     * 호출자는 사전 비교로 동일 상태에서는 호출하지 않을 책임을 가진다.
     */
    public void changeStatus(ItemStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    /**
     * 차세대 list 응답을 Item 필드에 매핑하는 공통 로직.
     * fromRaw / updateFromRaw 양쪽에서 호출.
     */
    private static void applyRawList(Item item, OnbidItemRaw raw) {
        item.thngNo         = raw.getCltrMngNo();
        item.plnmNo         = toStringOrNull(raw.getOnbidPbancNo());
        item.onbidCltrno    = raw.getOnbidCltrno();
        item.pbctNo         = raw.getPbctNo();
        item.pbctCdtnNo     = raw.getPbctCdtnNo();
        item.prptDivCd      = raw.getPrptDivCd();
        item.itemName       = raw.getOnbidCltrNm();
        item.sido           = raw.getLctnSdnm();
        item.sigungu        = raw.getLctnSggnm();
        item.eupMyunDong    = raw.getLctnEmdNm();
        item.itemAddress    = composeAddress(raw);
        item.appraisalPrice = raw.getApslEvlAmt();
        item.minBidPrice    = resolveMinBidPrice(raw);
        // bidPrgnNft 가 차세대 응답에서 거의 항상 1 로 와서 (= failCount 0) bid_history 와
        // 동기화된 기존 값을 덮어쓰면 안 된다. 큰 쪽을 유지.
        Integer rawFail = resolveFailCount(raw.getBidPrgnNft());
        if (item.failCount == null || rawFail > item.failCount) {
            item.failCount = rawFail;
        }
        item.bidStartDt     = parseOnbidDate(raw.getCltrBidBgngDt());
        item.bidEndDt       = parseOnbidDate(raw.getCltrBidEndDt());
        item.reductionRate  = resolveReductionRate(raw, item.minBidPrice, item.appraisalPrice);
        item.status         = resolveStatus(raw.getPbctStatNm());
        item.dpslMtdCd      = raw.getDspsMthodCd();
    }

    private static String composeAddress(OnbidItemRaw raw) {
        StringBuilder sb = new StringBuilder();
        appendIfPresent(sb, raw.getLctnSdnm());
        appendIfPresent(sb, raw.getLctnSggnm());
        appendIfPresent(sb, raw.getLctnEmdNm());
        return sb.length() == 0 ? null : sb.toString();
    }

    private static void appendIfPresent(StringBuilder sb, String value) {
        if (value == null || value.isBlank()) return;
        if (sb.length() > 0) sb.append(' ');
        sb.append(value.trim());
    }

    private static String toStringOrNull(Long value) {
        return value == null ? null : value.toString();
    }

    /**
     * 현재 최저입찰가 추정.
     * 차세대 응답에 직접 최저입찰가 number 가 없으므로 (감정가 × 감정가대비비율) 로 환산.
     * 비율 미존재 시 최초가({@code frstBidPrc}) 폴백.
     *
     * <p>비율 또는 fallback 이 0 으로 오는 경우 = 최저입찰가 미정 → null 로 정규화.
     * 실측: 차세대 응답에서 신규 등록 물건은 회차 미생성 상태라 비율 0 으로 옴.</p>
     */
    private static Long resolveMinBidPrice(OnbidItemRaw raw) {
        BigDecimal rate = raw.getApslPrcCtrsLowstBidRto();
        if (raw.getApslEvlAmt() != null && rate != null && rate.signum() > 0) {
            return BigDecimal.valueOf(raw.getApslEvlAmt())
                    .multiply(rate)
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                    .longValueExact();
        }
        Long fallback = raw.getFrstBidPrc();
        return (fallback == null || fallback == 0L) ? null : fallback;
    }

    /**
     * 차세대엔 직접적 유찰횟수 필드가 없음. {@code bidPrgnNft}(입찰진행회차) - 1 로 근사.
     */
    private static Integer resolveFailCount(Integer bidPrgnNft) {
        if (bidPrgnNft == null) return 0;
        return Math.max(0, bidPrgnNft - 1);
    }

    /**
     * 체감률: 차세대가 직접 제공하는 {@code apslPrcCtrsLowstBidRto} 우선 사용.
     * 없으면 minBidPrice/appraisalPrice 로 직접 계산.
     *
     * <p>비율 0 은 "회차 미생성" 신호로 간주 → null. minBidPrice 가 null 인 케이스도 자연스럽게 null.</p>
     */
    private static BigDecimal resolveReductionRate(OnbidItemRaw raw, Long minBidPrice, Long appraisalPrice) {
        BigDecimal rate = raw.getApslPrcCtrsLowstBidRto();
        if (rate != null && rate.signum() > 0) {
            return rate.setScale(2, RoundingMode.HALF_UP);
        }
        return calcReductionRate(minBidPrice, appraisalPrice);
    }

    /**
     * 차세대 온비드 상세 응답으로 상세 정보 업데이트.
     * <p>list 응답의 스칼라 필드는 그대로 갱신하고, detail-only 정보(도로명주소/조건/유의사항 등)를
     * itemAddress / gdsDetail 에 합성한다.</p>
     */
    public void updateDetail(OnbidItemDetailRaw raw) {
        // list 공통 필드는 list 매핑 로직 재사용
        applyRawList(this, raw);

        // detail 우선 주소 (도로명 > 지번 > 시도+시군구+동 합성)
        if (raw.getCltrRadr() != null && !raw.getCltrRadr().isBlank()) {
            this.itemAddress = raw.getCltrRadr().trim();
        } else if (raw.getZadrNm() != null && !raw.getZadrNm().isBlank()) {
            this.itemAddress = raw.getZadrNm().trim();
        }

        // gdsDetail = 입지/이용/기타 + 매수자격 + 유의사항 합성
        String composed = composeGdsDetail(raw);
        if (composed != null && !composed.isBlank()) {
            this.gdsDetail = composed;
        }

        // 등기권리/임차/감정평가 등 nested list 는 raw 그대로 JSONB 에 보관 → /rights, /tenants 등에서 파싱
        this.detailJson = raw;

        this.detailCollected = true;
        this.detailCollectedAt = Instant.now();
        this.updatedAt = Instant.now();
        this.cachedAt = Instant.now();
    }

    /**
     * 외부 API 가 상세 응답을 비공개/비제공으로 반환한 경우 영구 스킵 마킹.
     * Why: 빈 응답은 매 새벽 사이클마다 재호출되어 할당량을 낭비한다.
     * detailJson 은 null 그대로 두고 detailCollected=true 로만 마킹하여
     * findPendingDetailItems 쿼리에서 영구 제외한다.
     */
    public void markDetailUnavailable() {
        this.detailCollected = true;
        this.detailCollectedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 차세대 detail 의 텍스트 안내 필드들을 사람이 읽을 수 있는 한 덩어리로 합성.
     * 빈 항목은 자동 제외.
     */
    private static String composeGdsDetail(OnbidItemDetailRaw raw) {
        StringBuilder sb = new StringBuilder();
        appendSection(sb, "입지조건",   raw.getLocVntyPscdCont());
        appendSection(sb, "이용현황",   raw.getUtlzPscdCont());
        appendSection(sb, "인접조건",   raw.getIcdlCdtnCont());
        appendSection(sb, "기타사항",   raw.getCltrEtcCont());
        appendSection(sb, "공시지가",   raw.getDsplVldCont());
        appendSection(sb, "매수자격",   raw.getPurrQlfcCont());
        appendSection(sb, "유의사항",   raw.getPytnMtrsCont());
        return sb.length() == 0 ? null : sb.toString();
    }

    private static void appendSection(StringBuilder sb, String label, String value) {
        if (value == null || value.isBlank()) return;
        if (sb.length() > 0) sb.append("\n\n");
        sb.append("[").append(label).append("] ").append(value.trim());
    }

    // ----------------------------------------------------------------
    // Private helpers
    // ----------------------------------------------------------------

    /**
     * 온비드 날짜 문자열을 Instant 로 변환.
     * <ul>
     *   <li>{@code yyyyMMdd} (8자리) → 자정 (00:00:00 Asia/Seoul)</li>
     *   <li>{@code yyyyMMddHHmmss} (14자리) → 해당 시각 (Asia/Seoul)</li>
     * </ul>
     */
    private static Instant parseOnbidDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return null;
        String trimmed = dateStr.trim();
        try {
            if (trimmed.length() >= 14) {
                return LocalDateTime.parse(trimmed.substring(0, 14), ONBID_DATETIME_FMT)
                        .atZone(SEOUL_ZONE).toInstant();
            }
            if (trimmed.length() >= 8) {
                return LocalDate.parse(trimmed.substring(0, 8), ONBID_DATE_FMT)
                        .atStartOfDay(SEOUL_ZONE).toInstant();
            }
            return null;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * 체감률 계산: (최저입찰가 / 감정가) × 100
     */
    private static BigDecimal calcReductionRate(Long minBidPrice, Long appraisalPrice) {
        if (minBidPrice == null || appraisalPrice == null || appraisalPrice == 0) return null;
        return BigDecimal.valueOf(minBidPrice)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(appraisalPrice), 2, RoundingMode.HALF_UP);
    }

    /**
     * 온비드 THNG_ST_NM → ItemStatus 매핑.
     * 알 수 없는 상태는 ACTIVE로 보수적 처리.
     */
    private static ItemStatus resolveStatus(String thngStNm) {
        if (thngStNm == null) return ItemStatus.ACTIVE;
        return switch (thngStNm.trim()) {
            case "유찰" -> ItemStatus.FAILED;
            case "낙찰" -> ItemStatus.SOLD;
            case "취소", "취하", "중지" -> ItemStatus.CANCELLED;
            default -> ItemStatus.ACTIVE; // "진행" 포함
        };
    }
}
