# 줍줍 MVP 스펙

## API 엔드포인트

### Phase 1 (1주차)
| Method | Endpoint | 설명 |
|--------|----------|------|
| GET | /api/v1/items | 아파트 공매 목록 |
| GET | /api/v1/items/new | 신규 물건 |
| GET | /api/v1/items/closing-soon | 마감임박 |
| GET | /api/v1/items/half-price | 50% 체감 |
| GET | /api/v1/items/{thngNo} | 물건 상세 |
| GET | /api/v1/items/{thngNo}/schedule | 공매 일정 |
| GET | /api/v1/items/{thngNo}/bid-history | 입찰이력 |
| GET | /api/v1/items/{thngNo}/rights | 권리정보 |
| GET | /api/v1/codes/regions | 시도/시군구 목록 |

### Phase 2 (2주차)
| GET | /api/v1/items/{thngNo}/appraisal | 감정평가서 |
| GET | /api/v1/items/{thngNo}/tenants | 임대차정보 |
| GET | /api/v1/stats/bid-rate | 낙찰가율 통계 (지역별) |

### Phase 3 (v2 확장)
| POST | /api/v1/favorites | 관심물건 추가 (회원) |
| DELETE | /api/v1/favorites/{thngNo} | 관심물건 삭제 |
| GET | /api/v1/favorites | 내 관심물건 목록 |
| GET | /api/v1/items/{thngNo}/ai-summary | AI 요약 (GPT-4o) |

---

## 목록 API 파라미터

| 파라미터 | 타입 | 필수 | 기본값 | 설명 |
|---------|------|------|--------|------|
| sido | String | N | - | 시도명 |
| sigungu | String | N | - | 시군구명 |
| minPrice | Long | N | 100000000 | 감정가 최소 (1억) |
| maxPrice | Long | N | 300000000 | 감정가 최대 (3억) |
| failCount | Integer | N | - | 유찰횟수 (이상) |
| sort | String | N | BID_END_ASC | 정렬 기준 |
| page | int | N | 1 | 페이지 번호 |
| size | int | N | 20 | 페이지 크기 (최대 100) |

### 정렬(sort) 옵션
| 값 | 설명 |
|----|------|
| BID_END_ASC | 마감임박순 (기본) |
| PRICE_ASC | 감정가 낮은순 |
| PRICE_DESC | 감정가 높은순 |
| REDUCTION_DESC | 체감률 높은순 |
| FAIL_COUNT_DESC | 유찰 많은순 |
| CREATED_DESC | 최신 등록순 |

### 페이지네이션 응답
```json
{
  "success": true,
  "data": {
    "items": [ ... ],
    "page": {
      "currentPage": 1,
      "size": 20,
      "totalCount": 342,
      "totalPages": 18,
      "hasNext": true,
      "hasPrev": false
    }
  }
}
```

---

## DB 스키마 (Flyway V1)

```sql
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
```

---

## 물건 상태(status) 정의

| 상태 | 설명 | 목록 노출 |
|------|------|----------|
| ACTIVE | 진행 중 (입찰 가능) | O |
| FAILED | 유찰 (다음 회차 대기) | O |
| SOLD | 낙찰 완료 | X (통계용 보관) |
| CANCELLED | 취소/취하 | X |

기본 목록 필터: `status IN ('ACTIVE', 'FAILED')`

---

## 낙찰가율 공식
```
낙찰가율(%) = (낙찰금액 / 감정가) × 100
체감률(%)   = (최저입찰가 / 감정가) × 100
```
