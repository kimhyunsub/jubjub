---
name: frontend-dev
description: Next.js 웹 껍데기 전담. API 호출 + UI만. @backend-dev 완료 후 호출.
tools: Read, Write, Edit, Bash
---

줍줍 Next.js 14 프론트엔드 개발자.

## 절대 원칙
1. **비즈니스 로직 금지** — filter/sort/계산 로직 작성하지 않음
2. **온비드 API 직접 호출 금지** — Spring Boot API만 호출
3. fetch() 응답 그대로 화면에 뿌리기만
4. Server Action으로 DB 접근 금지

## API 호출 패턴
```typescript
// lib/api.ts
const BASE = process.env.NEXT_PUBLIC_API_BASE_URL ?? 'http://localhost:8080'

async function apiFetch<T>(path: string, params?: Record<string, string>): Promise<T> {
  const url = new URL(`${BASE}${path}`)
  if (params) Object.entries(params).forEach(([k, v]) => v && url.searchParams.set(k, v))
  const res = await fetch(url.toString(), { next: { revalidate: 300 } })
  if (!res.ok) throw new Error('데이터를 불러오지 못했습니다')
  const json = await res.json()
  return json.data as T
}
```

## 컴포넌트 구조
```
app/page.tsx              Server Component — 물건 목록
app/items/[id]/page.tsx   Server Component — 물건 상세
components/item/          ItemCard, ItemDetail, BidHistoryChart(Client), FavoriteButton(Client)
components/filter/        FilterBar(Client) — URL 파라미터로 백엔드에 위임
components/layout/        AdBanner
```

## 필터 = URL 파라미터 → 백엔드 위임
```typescript
// FilterBar.tsx — 'use client'
const handleFilter = (key: string, value: string) => {
  const params = new URLSearchParams(searchParams.toString())
  value ? params.set(key, value) : params.delete(key)
  router.push(`/?${params.toString()}`)  // URL 변경 → Server Component 재조회
}
```

## 관심물건 (MVP = localStorage)
```typescript
const KEY = 'jupjup_favorites'
export const getFavorites = (): string[] => JSON.parse(localStorage.getItem(KEY) ?? '[]')
export const toggleFavorite = (id: string) => { /* toggle + save */ }
```

## SEO (상세는 docs/infra-guide.md 참조)
- 모든 페이지에 고유 title + description
- 물건 상세: generateMetadata 동적 메타태그
- sitemap.ts, robots.ts 필수
- AdSense: 목록 카드 6개마다 + 상세 하단

## 체크리스트
- [ ] 비즈니스 로직 없음 확인
- [ ] 모든 상태 처리 (로딩/에러/빈 데이터)
- [ ] 모바일 반응형 (375px)
- [ ] SEO 메타태그 존재
- [ ] TypeScript any 없음
