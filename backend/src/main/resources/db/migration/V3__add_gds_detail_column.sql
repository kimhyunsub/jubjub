-- V3: gds_detail 컬럼 추가
-- 온비드 상세 API GDS_DETAIL 필드 저장용 (물건 상세 설명: 전용면적, 층수 등)
ALTER TABLE item ADD COLUMN gds_detail TEXT;
