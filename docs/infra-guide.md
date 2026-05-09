# 인프라 가이드

## Docker (로컬 개발)

`docker-compose.yml` 은 프로젝트 루트에 있음. PostgreSQL 만 관리 —
Spring Boot / Next.js 는 IDE 또는 `gradlew bootRun` / `npm run dev` 로 별도 실행.

```bash
# 기동 (백그라운드) — healthcheck 포함, healthy 될 때까지 대기
docker compose up -d --wait

# 상태 확인
docker compose ps

# 종료 (데이터 유지)
docker compose down

# 종료 + 데이터 삭제 (스키마부터 다시 시작하고 싶을 때)
docker compose down -v
```

DB 접속: `localhost:5432`, DB명: `jupjup`, 계정: `jupjup/jupjup1234`.
Flyway 마이그레이션(`backend/src/main/resources/db/migration`)은 Spring Boot 기동 시 자동 적용.

### psql 로 직접 접속

```bash
docker exec -it jubjub-postgres psql -U jupjup -d jupjup
```

---

## 배포 구조 (AWS Lightsail)

```
Cloudflare (DNS + CDN)
      ↓
Nginx (443 → 리버스 프록시)
  ├─ /api/*  → Spring Boot :8080
  └─ /*      → Next.js :3000
```

### Nginx 설정 예시
```nginx
server {
    listen 443 ssl;
    server_name jupjup.kr;

    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }

    location / {
        proxy_pass http://127.0.0.1:3000;
        proxy_set_header Host $host;
    }
}
```

### PM2로 프로세스 관리
```bash
# Backend
cd backend && ./gradlew bootJar
pm2 start "java -jar build/libs/jupjup-api.jar --spring.profiles.active=prod" --name api

# Frontend
cd frontend && npm run build
pm2 start npm --name web -- start
```

---

## .gitignore
```
# Backend
backend/src/main/resources/application-local.yml
backend/.gradle/
backend/build/

# Frontend
frontend/.env.local
frontend/node_modules/
frontend/.next/

# IDE
.idea/
*.iml
.vscode/

# Docker
docker-compose.override.yml

# OS
.DS_Store
```

---

## SEO 설정 (프론트)

### 필수 등록
1. Google Search Console — sitemap.xml 등록
2. 네이버 웹마스터 — 사이트 등록 + sitemap 제출
3. Google AdSense — 사이트 승인 신청

### Next.js SEO 파일
- `app/sitemap.ts` — 진행 중 물건 자동 생성
- `app/robots.ts` — 크롤링 허용
- `app/layout.tsx` — metadataBase, 기본 title template
- 물건 상세: `generateMetadata()` 동적 메타태그

### 물건 상세 메타태그 예시
```typescript
export async function generateMetadata({ params }): Promise<Metadata> {
  const item = await getItemDetail(params.id)
  const price = (item.appraisalPrice / 1e8).toFixed(1) + '억'
  return {
    title: `${item.itemName} — 감정가 ${price}`,
    description: `${item.sido} ${item.sigungu} 아파트 공매. 감정가 ${price}, 유찰 ${item.failCount}회.`,
    openGraph: { title: `${item.itemName}`, type: 'article', locale: 'ko_KR' },
  }
}
```

---

## 환경변수 정리

### Backend (application-local.yml / 환경변수)
| 변수 | 설명 |
|------|------|
| ONBID_API_KEY | 온비드 API 인증키 |
| DB_HOST | PostgreSQL 호스트 |
| DB_USER | DB 사용자 |
| DB_PASSWORD | DB 비밀번호 |
| SCHEDULER_ENABLED | 스케줄러 활성화 (로컬=false) |
| ALLOWED_ORIGINS | CORS 허용 도메인 |

### Frontend (.env.local)
| 변수 | 설명 |
|------|------|
| NEXT_PUBLIC_API_BASE_URL | Spring Boot API 주소 |
