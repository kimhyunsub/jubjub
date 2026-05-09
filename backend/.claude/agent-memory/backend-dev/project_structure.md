---
name: Project Structure
description: 줍줍 백엔드 패키지 레이아웃과 핵심 컴포넌트 위치
type: project
---

## 패키지 루트: com.jupjup

- `item/domain/Item.java` — 핵심 공매 물건 엔티티. @NoArgsConstructor(PROTECTED), 리플렉션으로만 테스트 생성 가능.
- `item/domain/ItemStatus.java` — ACTIVE / FAILED / SOLD / CANCELLED
- `item/repository/ItemRepository.java` — JPA 기본. findByThngNo, findByThngNoIn, findPendingDetailItems 포함.
- `item/repository/ItemQueryRepository.java` — QueryDSL 동적 쿼리 (목록/카운트)
- `item/service/ItemService.java` — searchItems (목록) + getItemDetail (단건 상세)
- `item/service/ItemService.ItemDetailServiceResult` — 서비스 내부 record, (data, message, isPartial)
- `item/controller/ItemController.java` — GET /api/v1/items, GET /api/v1/items/{thngNo}
- `item/mapper/ItemMapper.java` — MapStruct. toSummaryResponse, toDetailResponse
- `item/dto/ItemSummaryResponse.java` — 목록 DTO (record)
- `item/dto/ItemDetailResponse.java` — 상세 DTO (record)
- `common/response/ApiResponse.java` — 공통 응답 record. ok(data), of(data, message), fail(message)
- `common/exception/ResourceNotFoundException.java` — String message 단독 생성자 + (resourceName, id) 생성자 둘 다 존재
- `config/CacheConfig.java` — CACHE_REGIONS(24h/1), CACHE_ITEMS(5m/200), CACHE_ITEM_DETAIL(10m/500)
- `infra/onbid/OnbidApiClient.java` — 온비드 API 전용 호출 클라이언트 (WebClient)
- `infra/onbid/dto/OnbidItemRaw.java` — 목록 응답 raw DTO
- `infra/onbid/dto/OnbidItemDetailRaw.java` — 상세 응답 raw DTO (GDS_DETAIL 포함)

## DB 마이그레이션 파일 현황

- V1__init_schema.sql — 초기 스키마
- V2__add_item_composite_indexes.sql — 복합 인덱스
- V3__add_gds_detail_column.sql — gds_detail TEXT 컬럼 추가 (2026-04-19)

**Why:** V2가 이미 indexes로 존재해서 planner 명세의 V2 파일명 충돌을 V3로 회피.

## 상세 조회 API 전략 (P0-2 결정사항)

- DB-only, 온비드 lazy 호출 없음 (할당량 보호)
- detail_collected=false → 206 Partial Content + 수집 중 메시지
- SOLD / CANCELLED 상태도 상세는 200 노출 (목록만 숨김)
- 206 메시지가 상태 메시지보다 우선
