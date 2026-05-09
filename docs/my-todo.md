# 내가 해야 할 일 (User Action Items)

> 이 문서는 **Claude가 대신 못 하는, 오직 사람이 해야 하는 일** 만 정리합니다.
> 코드 수정/기획/리뷰는 Claude에게 시키면 되므로 여기 안 적습니다.
> 마지막 업데이트: 2026-04-30

---

## ✅ 완료 (참고용)

- [x] **차세대 온비드 API 5개 ID 확정** (15157207/16/47/52/54) — 2026-04-19
- [x] **P0/P1 API 4개 활용신청** (15157207/15157247/15157252/15157254) — 개발계정 자동승인
- [x] **`ONBID_SERVICE_KEY` 발급 + `backend/.env` 등록**
- [x] **차세대 응답 기반 코드 구현** — `OnbidApiClient`, `OnbidItemRaw`, `OnbidItemDetailRaw`, `OnbidBidResultRaw`, `OnbidBidResultDetailRaw`
- [x] **DB 마이그레이션 V5까지 적용** — V4 = 차세대 `bid_history` 확장 / V5 = `bid_date` NULL 허용
- [x] **`ADMIN_TRIGGER_TOKEN` 등 로컬 환경변수 세팅**
- [x] **실데이터 수집 검증** (2026-04-29) — LIST 9694 / DETAIL 50 / BID_HISTORY 1759 적재 OK
- [x] **수집 적재 정합성 픽스** — bid_history FK skip, 가격 0 → null 정규화, bid_round=pbctNsq, cltrOpbdDt 12자리 파싱
- [x] **사진 백엔드 proxy** — `/api/v1/items/{thngNo}/thumbnail`, `/photos/{idx}` (onbid octet-stream 우회)
- [x] **카드/정렬/필터 UX** — null-safe 슬롯, NULLS LAST, 진행중만 토글, "더 보기" 패턴
- [x] **코드조회 결정** — 옵션 A 자연 적용 (`item.sido/sigungu` distinct query, `RegionService`)

---

## 🔴 지금 당장 (블로커)

> (없음 — 운영 배포 단계로)

---

## 🟡 운영 배포 전 (나중에)

### 3. 운영계정 승격

- 개발계정(1,000건/일) → 운영계정(5,000~10,000건/일)
- [ ] 서비스 도메인 확보 (예: `jubjub.kr`)
- [ ] 서비스 화면 스크린샷 3~5장
- [ ] 활용사례 설명서 작성
- [ ] data.go.kr → "운영계정 전환 신청"

### 4. 프로덕션 환경변수 (AWS Lightsail)

- [ ] `ADMIN_TRIGGER_TOKEN` — 개발용과 **다른 값** 으로 재생성
- [ ] `ONBID_SERVICE_KEY` — 운영계정 키
- [ ] `SCHEDULER_ENABLED=true`
- [ ] `DB_URL`, `DB_USER`, `DB_PASSWORD` — RDS 또는 Lightsail DB
- [ ] `ALLOWED_ORIGINS` — 실제 도메인
- [ ] `.env` 대신 **Lightsail 환경변수 또는 AWS Secrets Manager** 권장

### 5. 도메인 / HTTPS / 모니터링

- [ ] 도메인 구매 (가비아/후이즈 등)
- [ ] Nginx + Let's Encrypt HTTPS (infra-guide.md 참고)
- [ ] CloudWatch 또는 Uptime Robot 헬스체크
- [ ] 에러 알림 (Slack/이메일) — `/actuator/health` 5xx 시

### 6. 법적 / 운영 준비

- [ ] **이용약관 / 개인정보처리방침** 작성 (최소 버전이라도)
- [ ] 공공데이터 **출처 표시** 서비스 하단에 명시:
  > "본 서비스는 한국자산관리공사 온비드 공공데이터를 활용하였습니다."
- [ ] **저작권/책임 한계 고지** — 실제 입찰 결과는 온비드 원본 기준

---

## 💡 까먹지 말 것

- **`.env` 는 깃에 커밋 금지** — `.gitignore` 매번 확인
- **`ADMIN_TRIGGER_TOKEN` 은 운영/개발 분리** — 같은 값 쓰면 로컬 실수로 운영 DB 건드림
- **1,000건/일 카운트** — 목록 + 상세 합산이라 금방 소진. `ApiQuotaManager` 가 900으로 제한하지만, 로컬 테스트 + 운영 동시 소진 방지 위해 키 분리 고려
- **백엔드 띄울 때마다 `.env` source 필요** — Spring Boot 가 자동 로드 안 함. `set -a && source backend/.env && set +a` 후 `./gradlew bootRun`
- **상세 응답은 회차 배열** — `getRlstDtlInf2` 의 `body.items.item` 은 같은 cltrMngNo 의 모든 회차(pbctNsq) 배열. DTO 는 `List<OnbidItemDetailRaw>` 유지
- **실응답 nullable 필드** — `reductionRate`, `appraisalPrice` 등 자주 null. frontend null-safe 필수

---

## 🔗 관련 문서

- [docs/mvp-spec.md](./mvp-spec.md) — API 엔드포인트, DB 스키마
- [docs/onbid-api-spec.md](./onbid-api-spec.md) — 차세대 응답 스펙
- [docs/scheduler-spec.md](./scheduler-spec.md) — 스케줄러 수집 전략
- [docs/infra-guide.md](./infra-guide.md) — Docker/배포/환경변수
