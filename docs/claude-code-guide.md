# Claude Code 사용 가이드

## 시작 전 준비
1. data.go.kr에서 API 키 3개 발급 (15000837, 15000920, 15000851)
2. `docker-compose up -d` (PostgreSQL)
3. application-local.yml에 API 키 설정

## 개발 순서
```
@planner → @backend-dev → @reviewer → @frontend-dev
```

## 실전 프롬프트 예시

```bash
# 1. 기획
@planner 아파트 공매 목록 페이지 기획해줘.
         필터: 시도/시군구, 감정가 1~3억, 유찰횟수. 정렬: 마감임박순.

# 2. 백엔드 API
@backend-dev planner 산출물대로 ItemController, ItemService 구현해줘.
             docs/mvp-spec.md 스키마 참고.

# 3. 검수
@reviewer 방금 만든 item 도메인 검수해줘.

# 4. 프론트
@frontend-dev /api/v1/items 붙여서 목록 페이지 만들어줘.

# 스케줄러 구현
@backend-dev 스케줄러 구현해줘. docs/scheduler-spec.md 참고.

# 인프라
@backend-dev Dockerfile 만들어줘. docs/infra-guide.md 참고.
```

## 에이전트가 상세 정보 필요할 때
에이전트 파일은 가볍게, 상세는 docs/를 Read로 참조:
- docs/mvp-spec.md — DB 스키마, API 파라미터, 정렬
- docs/onbid-api-spec.md — 온비드 응답 구조, DTO 매핑
- docs/scheduler-spec.md — 스케줄러, 할당량 관리
- docs/infra-guide.md — Docker, 배포, SEO, .gitignore
