-- ============================================================
-- V1: 줍줍 초기 스키마
-- ============================================================

-- 1. 물건 테이블
CREATE TABLE item (
    id                  BIGSERIAL PRIMARY KEY,
    thng_no             VARCHAR(50) UNIQUE NOT NULL,
    plnm_no             VARCHAR(50),
    sido                VARCHAR(50),
    sigungu             VARCHAR(50),
    eup_myun_dong       VARCHAR(50),
    item_name           VARCHAR(200),
    item_address        VARCHAR(300),
    appraisal_price     BIGINT,
    min_bid_price       BIGINT,
    fail_count          INTEGER DEFAULT 0,
    reduction_rate      DECIMAL(5,2),
    bid_start_dt        TIMESTAMP,
    bid_end_dt          TIMESTAMP,
    status              VARCHAR(20) DEFAULT 'ACTIVE',
    dpsl_mtd_cd         VARCHAR(10),
    detail_collected    BOOLEAN DEFAULT FALSE,
    detail_collected_at TIMESTAMP,
    detail_json         JSONB,
    rights_summary      TEXT,
    raw_json            JSONB,
    cached_at           TIMESTAMP NOT NULL,
    updated_at          TIMESTAMP DEFAULT NOW(),
    created_at          TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_item_sido ON item(sido);
CREATE INDEX idx_item_sigungu ON item(sido, sigungu);
CREATE INDEX idx_item_price ON item(appraisal_price);
CREATE INDEX idx_item_bid_end ON item(bid_end_dt);
CREATE INDEX idx_item_status ON item(status);
CREATE INDEX idx_item_fail ON item(fail_count);
CREATE INDEX idx_item_detail ON item(detail_collected);

-- 2. 입찰이력 테이블
CREATE TABLE bid_history (
    id                  BIGSERIAL PRIMARY KEY,
    thng_no             VARCHAR(50) NOT NULL REFERENCES item(thng_no),
    bid_date            DATE NOT NULL,
    bid_round           INTEGER,
    bid_result          VARCHAR(20),
    bid_count           INTEGER,
    winning_price       BIGINT,
    appraisal_price     BIGINT,
    bid_rate            DECIMAL(6,2),
    raw_json            JSONB,
    created_at          TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_bid_thng ON bid_history(thng_no);
CREATE INDEX idx_bid_date ON bid_history(bid_date);
CREATE INDEX idx_bid_result ON bid_history(bid_result);

-- 3. 온비드 코드 테이블
CREATE TABLE onbid_code (
    id                  BIGSERIAL PRIMARY KEY,
    code_type           VARCHAR(30) NOT NULL,
    code_value          VARCHAR(50) NOT NULL,
    code_name           VARCHAR(100) NOT NULL,
    parent_code         VARCHAR(50),
    sort_order          INTEGER DEFAULT 0,
    updated_at          TIMESTAMP DEFAULT NOW(),
    UNIQUE(code_type, code_value)
);

CREATE INDEX idx_code_type ON onbid_code(code_type);
CREATE INDEX idx_code_parent ON onbid_code(code_type, parent_code);

-- 4. 수집 이력 테이블
CREATE TABLE collect_log (
    id                  BIGSERIAL PRIMARY KEY,
    collect_type        VARCHAR(50) NOT NULL,
    status              VARCHAR(20) NOT NULL,
    collected_count     INTEGER,
    error_message       TEXT,
    started_at          TIMESTAMP NOT NULL,
    finished_at         TIMESTAMP
);
