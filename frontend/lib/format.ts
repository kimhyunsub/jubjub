// 표시용 포맷 유틸리티 — 순수 표현 변환만 (비즈니스 로직 없음)

/**
 * 숫자를 한국어 금액 단위로 포맷
 * 예) 250000000 → "2억 5,000만"
 */
export function formatKoreanPrice(amount: number): string {
  const eok = Math.floor(amount / 100_000_000);
  const man = Math.floor((amount % 100_000_000) / 10_000);

  if (eok > 0 && man > 0) {
    return `${eok}억 ${man.toLocaleString("ko-KR")}만`;
  }
  if (eok > 0) {
    return `${eok}억`;
  }
  return `${man.toLocaleString("ko-KR")}만`;
}

/**
 * ISO 8601 날짜 문자열을 D-day 형식으로 포맷
 * 예) "2026-04-20T17:00:00Z" → "D-2" / "D-day" / "마감"
 */
export function formatDday(isoDateStr: string): string {
  const now = new Date();
  const target = new Date(isoDateStr);
  const diffMs = target.getTime() - now.getTime();
  const diffDays = Math.ceil(diffMs / (1000 * 60 * 60 * 24));

  if (diffDays < 0) return "마감";
  if (diffDays === 0) return "D-day";
  return `D-${diffDays}`;
}

/**
 * 온비드 yyyyMMdd 문자열을 사람이 읽는 형식으로 포맷
 * 예) "20180502" → "2018. 05. 02."
 */
export function formatYmd(ymd: string | null | undefined): string {
  if (!ymd || ymd.length !== 8) return "-";
  return `${ymd.slice(0, 4)}. ${ymd.slice(4, 6)}. ${ymd.slice(6, 8)}.`;
}

/**
 * ISO 8601 날짜 문자열을 한국어 날짜 형식으로 포맷
 * 예) "2026-04-20T17:00:00Z" → "2026. 04. 20."
 */
export function formatDate(isoDateStr: string): string {
  const date = new Date(isoDateStr);
  return date.toLocaleDateString("ko-KR", {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  });
}
