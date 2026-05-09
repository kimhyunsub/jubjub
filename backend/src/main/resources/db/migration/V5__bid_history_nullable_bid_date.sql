-- ============================================================
-- V5: bid_history.bid_date NOT NULL 제약 제거
-- ============================================================
--
-- 차세대 getCltrBidRsltList2 응답의 cltrOpbdDt(개찰일시) 가 빈 값으로
-- 내려오는 케이스가 존재 (예: pbctStatNm="입찰마감" 인데 개찰일시 미기재).
--
-- V1__init_schema 에서 bid_date DATE NOT NULL 로 잡혔고
-- V4 에서 타입만 TIMESTAMP 로 변경, NOT NULL 은 그대로 남아 있어
-- BID_HISTORY 수집 시 NotNullViolation 발생.
-- ============================================================

ALTER TABLE bid_history
    ALTER COLUMN bid_date DROP NOT NULL;
