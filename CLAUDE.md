# 줍줍 — 아파트 공매 전문 서비스

소액 투자자(1~10억대)를 위한 아파트 공매 전문 서비스.

## 아키텍처
```
[Next.js 웹]  ←┐
               ├→ [Spring Boot API] ←→ [PostgreSQL]
[앱 — 추후]  ←┘        ↑
                  스케줄러로 수집
                       ↓
                 [온비드 공공API]
```

## 핵심 원칙
- 비즈니스 로직 100% Spring Boot. Next.js는 API 호출 + UI만.
- 온비드 API는 스케줄러가 DB에 수집. 사용자 요청은 DB에서 서빙.
- API 응답은 웹/앱 공용 범용 포맷. 웹 전용 응답 만들기 금지.

## 기술 스택
- Backend: Java 21, Spring Boot 3.x, JPA, QueryDSL, WebClient, Caffeine Cache
- Frontend: Next.js 14 (App Router), TypeScript, Tailwind, shadcn/ui
- DB: PostgreSQL + Flyway
- Infra: AWS Lightsail, Nginx, Docker, GitHub Actions

## 에이전트
- @planner — 기획 + REST API 스펙
- @backend-dev — Spring Boot API (비즈니스 로직 전부)
- @frontend-dev — Next.js 웹 껍데기 (API 호출 + UI)
- @reviewer — 보안/품질 검수

## 개발 순서
```
@planner → @backend-dev → @reviewer → @frontend-dev
```

## 상세 레퍼런스 (에이전트가 필요 시 Read로 참조)
- docs/mvp-spec.md — API 엔드포인트, DB 스키마, 정렬/페이지네이션
- docs/onbid-api-spec.md — 온비드 API 실제 응답 구조, DTO 매핑
- docs/scheduler-spec.md — 스케줄러 수집 전략, 할당량 관리
- docs/infra-guide.md — Docker, 배포, .gitignore

## 코드 컨벤션
- 패키지: com.jupjup
- 온비드 호출은 infra/onbid/OnbidApiClient에서만
- Entity 직접 반환 금지 → DTO 변환 (MapStruct)
- RestTemplate 금지 → WebClient만
- any/raw type 금지, N+1 금지, API 키 하드코딩 금지

## 공통 응답 포맷
```json
{ "success": true, "data": { ... }, "message": null, "timestamp": "..." }
```

## 타겟 물건
- 용도: 아파트 (CTGR_HIRK_ID_MID=10200)
- 감정가: 1~10억 기본 필터
- 상태: ACTIVE / FAILED만 목록 노출. SOLD/CANCELLED는 통계용 보관.
