-- ============================================================
-- V6: item 테이블에 온비드 deep link 식별자 컬럼 추가
-- ============================================================
--
-- 부동산 상세 deep link 합성에 필요한 5개 식별자 중
-- 기존 plnm_no(=onbidPbancNo) 외 누락된 4개를 컬럼으로 노출.
--
-- 데이터 backfill 은 다음 LIST 트리거 시 자동 채워짐
-- (Item.applyRawList 가 OnbidItemRaw 의 새 필드 매핑).
-- ============================================================

ALTER TABLE item
    ADD COLUMN IF NOT EXISTS onbid_cltrno  BIGINT,
    ADD COLUMN IF NOT EXISTS pbct_no       BIGINT,
    ADD COLUMN IF NOT EXISTS pbct_cdtn_no  BIGINT,
    ADD COLUMN IF NOT EXISTS prpt_div_cd   VARCHAR(10);
