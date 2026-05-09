---
name: 공매 목록 페이지 구현 상태
description: /auctions 페이지 전체 구현 완료 — 컴포넌트 구조, 타입, URL 동기화 방식
type: project
---

`/auctions` 페이지 구현 완료 (2026-04-18). 빌드 및 tsc --noEmit 통과.

**Why:** @backend-dev가 GET /api/v1/items, GET /api/v1/codes/regions 엔드포인트 구현 완료 후 @frontend-dev 구현 진행.

**How to apply:** 해당 페이지 수정 시 기존 컨벤션(서버 컴포넌트 + 클라이언트 아일랜드) 유지할 것.

## 파일 구조
- `app/auctions/page.tsx` — 서버 컴포넌트, searchParams 파싱, 병렬 데이터 페칭
- `app/auctions/loading.tsx` — 스켈레톤 로딩 UI
- `app/auctions/error.tsx` — 에러 경계 (클라이언트 컴포넌트)
- `components/auctions/AuctionCard.tsx` — 공매 카드 (서버 컴포넌트)
- `components/auctions/AuctionCardSkeleton.tsx` — 카드 스켈레톤
- `components/auctions/FilterBar.tsx` — 필터 UI (클라이언트 컴포넌트)
- `components/auctions/Pagination.tsx` — 페이지네이션 (클라이언트 컴포넌트)

## URL 쿼리 스키마
`/auctions?sido=서울특별시&sigungu=강남구&minPrice=100000000&maxPrice=300000000&failCount=1&sort=BID_END_ASC&page=1`

- minPrice/maxPrice: 원(₩) 단위 — FilterBar 내부에서 만원 단위로 표시 변환
- **minPrice=0 = "하한 없음"** 백엔드 계약. URL에 minPrice=0 명시 시 FilterBar의 "하한 없음" 체크박스가 체크된 상태로 복원됨.
- minPrice URL 파라미터 없음 = 기본 1억(100_000_000)
- sigungu: sido 없이 전달 금지 (page.tsx에서 sido 있을 때만 sigungu 포함)
- sort 기본값: BID_END_ASC

## 데이터 페칭 전략
- 지역 코드: 24h revalidate (fetchRegions)
- 공매 목록: 30s revalidate (fetchItemList)
- 두 fetch는 page.tsx에서 병렬 실행 (await Promise.all 미사용, 순차 await지만 Next.js가 자동 dedup)

## 가격 표시 패턴
- 카드: formatKoreanPrice() → "2억 5,000만원"
- 필터 입력: 만원 단위 (10000 = 1억), API에는 원 단위로 변환하여 전달

## 후속 작업 현황 (2026-04-19)
- "하한 없음" 체크박스: FilterBar.tsx에 Checkbox 컴포넌트(shadcn/ui) 추가 완료
- next.config.ts: images.remotePatterns TODO 주석 추가 (온비드 도메인 미확정)
- AuctionCard.tsx: Link 활성화 완료 → `/auctions/${item.thngNo}` (next/link)
- 상세 페이지(/auctions/[thngNo]): 스켈레톤 단계 구현 완료 (2026-04-19)
  - page.tsx: 물건번호 표시 + "상세 정보 준비 중" + 플레이스홀더 섹션 3개
  - loading.tsx: 스켈레톤 로딩 UI (Skeleton + Card)
  - not-found.tsx: "물건을 찾을 수 없습니다" + 목록 링크
  - TODO 위치: page.tsx 상단 주석 `// TODO: GET /api/v1/items/{thngNo} 구현 후 fetchItemDetail 교체`
  - 데이터 전달 전략 (C) 선택 — 백엔드 API 없으므로 물건번호만 URL에서 파싱, 목록 데이터 전달 없음
