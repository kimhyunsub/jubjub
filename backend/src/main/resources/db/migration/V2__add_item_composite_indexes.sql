-- ============================================================
-- V2: 목록 API 성능을 위한 복합 인덱스 추가
-- ============================================================

-- 마감임박순 정렬 (BID_END_ASC) + 상태 필터
CREATE INDEX idx_item_status_bid_end ON item (status, bid_end_dt ASC);

-- 감정가 정렬 (PRICE_ASC/DESC) + 상태 필터
CREATE INDEX idx_item_status_price ON item (status, appraisal_price ASC);

-- 지역 필터 + 상태 필터
CREATE INDEX idx_item_sido_sigungu_status ON item (sido, sigungu, status);
