package com.jupjup.bid.domain;

import com.jupjup.infra.onbid.dto.OnbidBidResultRaw;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 공매 입찰결과 이력 엔티티.
 * 차세대 온비드 {@code getCltrBidRsltList}(15157252) 응답 1행 = 1 record.
 *
 * <p>자연 키: {@code (thngNo, pbctNo, bidRound)} — 1 물건당 N개의 공매 × 회차.
 * upsert 시 이 키로 기존 row 조회 후 update, 없으면 insert.</p>
 */
@Entity
@Table(name = "bid_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BidHistory {

    private static final DateTimeFormatter ONBID_DATE_FMT       = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter ONBID_DATETIME_FMT   = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter ONBID_DATETIME_FMT_M = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final ZoneId SEOUL_ZONE = ZoneId.of("Asia/Seoul");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 물건관리번호 (Item.thngNo 와 동일 — cltrMngNo) */
    @Column(name = "thng_no", nullable = false, length = 50)
    private String thngNo;

    /** 공매번호 — 자연 키 일부 */
    @Column(name = "pbct_no")
    private Long pbctNo;

    /** 입찰 회차 — 자연 키 일부 (pbctsn 또는 pbctNsq) */
    @Column(name = "bid_round")
    private Integer bidRound;

    @Column(name = "onbid_cltrno")
    private Long onbidCltrno;

    @Column(name = "onbid_pbanc_no")
    private Long onbidPbancNo;

    /** 개찰일시 (cltrOpbdDt) */
    @Column(name = "bid_date")
    private Instant bidDate;

    @Column(name = "bid_status_cd", length = 10)
    private String bidStatusCd;

    /** 결과 상태명 (낙찰/유찰/취소 등) */
    @Column(name = "bid_result", length = 20)
    private String bidResult;

    /** 유효 입찰자 수 (vldBddrNope) */
    @Column(name = "bid_count")
    private Integer bidCount;

    /** 무효 입찰자 수 (nfctBddrNope) */
    @Column(name = "invalid_bid_count")
    private Integer invalidBidCount;

    /** 낙찰가 (scfbAmt) */
    @Column(name = "winning_price")
    private Long winningPrice;

    @Column(name = "appraisal_price")
    private Long appraisalPrice;

    /** 감정가 대비 낙찰가율 (%) — apslPrcCtrsScfbPrcRto */
    @Column(name = "bid_rate", precision = 6, scale = 2)
    private BigDecimal bidRate;

    /** 감정가 대비 최저입찰가율 (%) — apslPrcCtrsLowstBidRto */
    @Column(name = "lowst_bid_ratio", precision = 6, scale = 2)
    private BigDecimal lowstBidRatio;

    @Column(name = "collected_at")
    private Instant collectedAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "created_at")
    private Instant createdAt;

    /** 응답 원본 — 회차 식별/개찰일시 필드 의미 검증 등 디버깅용 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_json", columnDefinition = "jsonb")
    private OnbidBidResultRaw rawJson;

    // ----------------------------------------------------------------
    // Factory / update
    // ----------------------------------------------------------------

    public static BidHistory fromRaw(OnbidBidResultRaw raw) {
        BidHistory h = new BidHistory();
        applyRaw(h, raw);
        Instant now = Instant.now();
        h.collectedAt = now;
        h.createdAt   = now;
        h.updatedAt   = now;
        return h;
    }

    public void updateFromRaw(OnbidBidResultRaw raw) {
        applyRaw(this, raw);
        this.updatedAt = Instant.now();
    }

    private static void applyRaw(BidHistory h, OnbidBidResultRaw raw) {
        h.thngNo          = raw.getCltrMngNo();
        h.pbctNo          = raw.getPbctNo();
        h.bidRound        = parseBidRound(raw.getPbctsn(), raw.getPbctNsq());
        h.onbidCltrno     = raw.getOnbidCltrno();
        h.onbidPbancNo    = raw.getOnbidPbancNo();
        h.bidDate         = parseOnbidDate(raw.getCltrOpbdDt());
        h.bidStatusCd     = raw.getPbctStatCd();
        h.bidResult       = raw.getPbctStatNm();
        h.bidCount        = raw.getVldBddrNope();
        h.invalidBidCount = raw.getNfctBddrNope();
        h.winningPrice    = parseScfbAmt(raw.getScfbAmt());
        h.appraisalPrice  = raw.getApslEvlAmt();
        h.bidRate         = raw.getApslPrcCtrsScfbPrcRto();
        h.lowstBidRatio   = raw.getApslPrcCtrsLowstBidRto();
        h.rawJson         = raw;
    }

    /**
     * V2.1 spec — scfbAmt 는 VARCHAR. 복수 낙찰 시 파이프({@code |}) 구분.
     * 첫 segment 만 Long 으로 변환 (대표 낙찰가). 빈 문자열·잘못된 값은 null.
     */
    private static Long parseScfbAmt(String scfbAmt) {
        if (scfbAmt == null || scfbAmt.isBlank()) return null;
        String head = scfbAmt.contains("|") ? scfbAmt.substring(0, scfbAmt.indexOf('|')) : scfbAmt;
        try {
            return Long.parseLong(head.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 회차 식별자.
     *
     * <p>실측: 차세대 입찰결과 응답에서 {@code pbctsn} 은 한 cltrMngNo 안에서 항상 "1" 로 동일하게 옴
     * (의미가 회차 아님). 회차/순번을 구분하는 건 {@code pbctNsq} 다. 그래서 pbctNsq 우선.</p>
     */
    private static Integer parseBidRound(String pbctsn, String pbctNsq) {
        String value = (pbctNsq != null && !pbctNsq.isBlank()) ? pbctNsq : pbctsn;
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 온비드 일시 문자열 → Instant (Asia/Seoul).
     * 실측 길이: 14(yyyyMMddHHmmss), 12(yyyyMMddHHmm), 8(yyyyMMdd).
     * 입찰결과 cltrOpbdDt 는 분 단위 12자리로 옴 — 처음엔 14/8 만 처리해서 100% NULL 이었음.
     */
    private static Instant parseOnbidDate(String value) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        try {
            if (trimmed.length() == 14) {
                return LocalDateTime.parse(trimmed, ONBID_DATETIME_FMT)
                        .atZone(SEOUL_ZONE).toInstant();
            }
            if (trimmed.length() == 12) {
                return LocalDateTime.parse(trimmed, ONBID_DATETIME_FMT_M)
                        .atZone(SEOUL_ZONE).toInstant();
            }
            if (trimmed.length() == 8) {
                return LocalDateTime.of(java.time.LocalDate.parse(trimmed, ONBID_DATE_FMT),
                                java.time.LocalTime.MIDNIGHT)
                        .atZone(SEOUL_ZONE).toInstant();
            }
        } catch (DateTimeParseException ignored) {
        }
        return null;
    }
}
