---
name: 줍줍 프론트엔드 프로젝트 구조
description: Next.js 프로젝트 위치, 스택, 초기 설정 상태 요약
type: project
---

Next.js 앱은 `/Users/hyeonseobkim/workspace/jubjub/frontend/`에 위치. `/frontend/` 디렉토리가 비어있어 보이지만 실제 Next.js 프로젝트가 맞음.

**Why:** 루트 `/Users/hyeonseobkim/workspace/jubjub/`는 monorepo 루트이고 `backend/`, `frontend/`, `docs/` 등이 있음.

**How to apply:** 항상 `/Users/hyeonseobkim/workspace/jubjub/frontend/`를 프론트엔드 루트로 사용할 것.

## 스택 실제 버전
- Next.js 16.2.4 (package.json 기준 — CLAUDE.md의 14와 다름, 실제는 16)
- React 19.2.4
- @base-ui/react (shadcn/ui 대신 이 라이브러리 사용 — Select, Badge 등)
- Tailwind CSS v4
- TypeScript strict 모드

## 환경변수
- `NEXT_PUBLIC_API_BASE_URL` — `.env.local`에 `http://localhost:8080` 설정됨
- `.env.local.example` 존재

## 주요 디렉토리
- `app/` — App Router 페이지 (auctions, layout, page)
- `components/auctions/` — 공매 관련 컴포넌트
- `components/ui/` — shadcn/base-ui 래퍼 컴포넌트
- `lib/` — api-client.ts, format.ts, utils.ts
- `types/api.ts` — 공통 API 타입 정의
