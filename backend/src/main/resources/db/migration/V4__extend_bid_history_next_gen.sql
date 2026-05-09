-- ============================================================
-- V4: bid_history 차세대 온비드 입찰결과 (15157252/15157254) 확장
-- ============================================================
--
-- 차세대 API 자연 키: (cltrMngNo, pbctNo, pbctsn) — 1 물건당 N개의 공매 × 회차
-- bid_date 는 개찰일시(cltrOpbdDt: yyyyMMddHHmmss) 를 담기 위해 TIMESTAMP 로 확장
-- ============================================================

-- 1) 차세대 식별자 / 통계 필드 추가
ALTER TABLE bid_history
    ADD COLUMN IF NOT EXISTS pbct_no            BIGINT,
    ADD COLUMN IF NOT EXISTS onbid_cltrno       BIGINT,
    ADD COLUMN IF NOT EXISTS onbid_pbanc_no     BIGINT,
    ADD COLUMN IF NOT EXISTS bid_status_cd      VARCHAR(10),
    ADD COLUMN IF NOT EXISTS invalid_bid_count  INTEGER,
    ADD COLUMN IF NOT EXISTS lowst_bid_ratio    DECIMAL(6,2),
    ADD COLUMN IF NOT EXISTS collected_at       TIMESTAMP DEFAULT NOW(),
    ADD COLUMN IF NOT EXISTS updated_at         TIMESTAMP DEFAULT NOW();

-- 2) bid_date: DATE → TIMESTAMP (개찰일시 yyyyMMddHHmmss 보존)
ALTER TABLE bid_history
    ALTER COLUMN bid_date TYPE TIMESTAMP USING bid_date::timestamp;

-- 3) 차세대 자연 키 UNIQUE — upsert 안정성
--    (thng_no, pbct_no, bid_round) 기준. pbct_no 가 NULL 인 legacy row 는 제외 (조건부 unique).
CREATE UNIQUE INDEX IF NOT EXISTS uq_bid_history_natural_key
    ON bid_history(thng_no, pbct_no, bid_round)
    WHERE pbct_no IS NOT NULL;

-- 4) 통계 조회용 인덱스
CREATE INDEX IF NOT EXISTS idx_bid_status     ON bid_history(bid_status_cd);
CREATE INDEX IF NOT EXISTS idx_bid_collected  ON bid_history(collected_at);
