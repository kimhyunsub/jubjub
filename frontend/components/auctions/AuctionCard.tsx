import Image from "next/image";
import Link from "next/link";
import { Home } from "lucide-react";
import WatchButton from "@/components/auctions/WatchButton";
import { resolveApiUrl } from "@/lib/api-client";
import type { ItemSummary } from "@/types/api";

interface AuctionCardProps {
  item: ItemSummary;
  /**
   * 첫 SSR 페인트에서만 stagger fadeUp 애니메이션 적용.
   * "더 보기" 로 추가되는 카드는 animateIn=false 로 즉시 노출 (로딩바와 동기화).
   */
  animateIn?: boolean;
  index?: number;
}

/**
 * 시안 결 가로형 카드 — 데스크탑 한 줄에 1개, 모바일에서 세로 스택으로 자동 변환.
 * 썸네일 좌(고정폭) + 정보 우(flex-1).
 */
export default function AuctionCard({
  item,
  animateIn = true,
  index = 0,
}: AuctionCardProps) {
  const location = [item.sido, item.sigungu, item.eupMyunDong]
    .filter(Boolean)
    .join(" · ");
  const thumbSrc = resolveApiUrl(item.thumbnailUrl);

  const dDay = formatDday(item.bidEndDt);
  const isUrgent = dDay.kind === "soon" && dDay.days !== null && dDay.days <= 3;
  // 유찰 매물은 다음 회차 일정이 응답에 없어 D-day 가 항상 "마감" 으로 보임 →
  // 사용자 혼란 방지를 위해 FAILED 는 "회차 종료" 라벨로 표시.
  const isFailedClosed = item.status === "FAILED" && dDay.kind === "closed";
  const isClosed = dDay.kind === "closed" && !isFailedClosed;

  return (
    <Link
      href={`/auctions/${item.thngNo}`}
      className={
        "group block " + (animateIn ? "animate-[fadeUp_400ms_both]" : "")
      }
      style={animateIn ? { animationDelay: `${index * 60}ms` } : undefined}
    >
      <article className="flex overflow-hidden rounded-xl border border-gray-200 bg-white transition-[border-color,box-shadow] duration-200 group-hover:border-emerald-600 group-hover:shadow-[0_0_0_1px_#05966920] max-sm:flex-col">
        {/* 썸네일 */}
        <div className="relative flex w-[200px] min-h-[150px] flex-shrink-0 items-center justify-center bg-gray-50 max-sm:w-full max-sm:min-h-[140px]">
          {thumbSrc ? (
            <Image
              src={thumbSrc}
              alt={item.itemName}
              fill
              sizes="(max-width: 640px) 100vw, 200px"
              className="object-cover"
              unoptimized
            />
          ) : (
            <Home className="h-7 w-7 text-gray-300" strokeWidth={1.2} />
          )}

          {/* 상태 뱃지 */}
          <span
            className={
              "absolute left-2.5 top-2.5 rounded-md border px-2 py-0.5 text-[11px] font-semibold backdrop-blur-sm " +
              (item.status === "ACTIVE"
                ? "border-emerald-200 bg-emerald-50/95 text-emerald-700"
                : "border-amber-200 bg-amber-50/95 text-amber-700")
            }
          >
            {item.status === "ACTIVE" ? "진행중" : "유찰"}
          </span>

          {/* D-day 뱃지 (유찰 매물은 "회차 종료" 로 라벨 변경) */}
          <span
            className={
              "absolute right-2.5 top-2.5 rounded-md border px-2 py-0.5 text-[11px] font-bold tabular-nums backdrop-blur-sm " +
              (isFailedClosed
                ? "border-amber-200 bg-amber-50/95 text-amber-700"
                : isClosed
                  ? "border-gray-200 bg-gray-100 text-gray-500"
                  : isUrgent
                    ? "border-red-200 bg-red-50/95 text-red-600"
                    : "border-gray-200 bg-gray-50/95 text-gray-600")
            }
          >
            {isFailedClosed ? "회차 종료" : dDay.label}
          </span>
        </div>

        {/* 정보 */}
        <div className="flex min-w-0 flex-1 flex-col justify-center gap-0.5 px-4 py-3.5">
          {/* 1줄: 물건명 + 즐겨찾기 */}
          <div className="flex items-start justify-between gap-2">
            <h3 className="min-w-0 flex-1 truncate text-[14px] font-semibold leading-snug text-gray-900">
              {item.itemName}
            </h3>
            <WatchButton item={item} variant="corner" />
          </div>

          {/* 2줄: 위치 */}
          <p className="mt-0.5 text-[12px] leading-snug text-gray-400">
            {location}
          </p>

          {/* 3줄: 가격 — 회차 진행 여부에 따라 위계 다름.
              회차 미생성(99%) → 감정가만 크게, 부가 슬롯 없음.
              회차 진행 → 최저입찰가가 메인(그린), 감정가는 작게 보조. */}
          <PriceRow item={item} />

          {/* 4줄: 메타 */}
          <Meta
            failCount={item.failCount}
            bidEndDt={item.bidEndDt}
            isFresh={
              item.failCount === 0 &&
              (item.minBidPrice == null || item.minBidPrice <= 0)
            }
            isFailedClosed={isFailedClosed}
          />
        </div>
      </article>
    </Link>
  );
}

/* ── helpers ────────────────────────────────────────────── */

/**
 * 가격 행 — 회차 진행 여부로 위계 분기.
 *  - 회차 미생성(99%): 감정가만 크게 강조 (메인)
 *  - 회차 진행:        최저입찰가 그린 메인 + 감정가/체감률 보조
 */
function PriceRow({ item }: { item: ItemSummary }) {
  const hasMinBid = item.minBidPrice != null && item.minBidPrice > 0;
  const hasReduction = item.reductionRate != null && item.reductionRate > 0;

  if (hasMinBid) {
    return (
      <div className="mt-2.5 flex flex-wrap items-baseline gap-x-4 gap-y-1">
        <div>
          <div className="mb-px text-[11px] text-gray-400">최저입찰가</div>
          <div className="text-[18px] font-extrabold tabular-nums tracking-tight text-emerald-600">
            <FormattedKoreanPrice value={item.minBidPrice!} />
          </div>
        </div>
        <div>
          <div className="mb-px text-[11px] text-gray-400">감정가</div>
          <div className="text-[13px] font-medium tabular-nums text-gray-500">
            <FormattedKoreanPrice value={item.appraisalPrice ?? 0} />
          </div>
        </div>
        {hasReduction && (
          <div>
            <div className="mb-px text-[11px] text-gray-400">체감률</div>
            <div className="text-[14px] font-bold tabular-nums text-emerald-600">
              {item.reductionRate!.toFixed(0)}%
            </div>
          </div>
        )}
      </div>
    );
  }

  // 신규 등록 (회차 미생성) — 감정가만 메인.
  return (
    <div className="mt-2.5">
      <div className="mb-px text-[11px] text-gray-400">감정가</div>
      <div className="text-[18px] font-extrabold tabular-nums tracking-tight text-gray-900">
        {item.appraisalPrice != null ? (
          <FormattedKoreanPrice value={item.appraisalPrice} />
        ) : (
          <span className="text-gray-300">-</span>
        )}
      </div>
    </div>
  );
}

function FormattedKoreanPrice({ value }: { value: number }) {
  const eok = Math.floor(value / 100_000_000);
  const man = Math.floor((value % 100_000_000) / 10_000);
  if (eok > 0 && man > 0) {
    return (
      <>
        {eok}
        <span className="text-[0.75em] font-medium">억</span>{" "}
        {man.toLocaleString("ko-KR")}
        <span className="text-[0.75em] font-medium">만</span>
      </>
    );
  }
  if (eok > 0) {
    return (
      <>
        {eok}
        <span className="text-[0.75em] font-medium">억</span>
      </>
    );
  }
  return (
    <>
      {Math.floor(value / 10_000).toLocaleString("ko-KR")}
      <span className="text-[0.75em] font-medium">만</span>
    </>
  );
}

function Meta({
  failCount,
  bidEndDt,
  isFresh,
  isFailedClosed,
}: {
  failCount: number;
  bidEndDt: string;
  isFresh: boolean;
  isFailedClosed: boolean;
}) {
  const parts = [
    failCount > 0 ? `유찰 ${failCount}회` : null,
    // 유찰 종료 매물은 "마감 일자" 가 의미 없으니 제외, 진행/신규만 노출.
    isFailedClosed ? null : `마감 ${formatBidEnd(bidEndDt)}`,
  ].filter((v): v is string => Boolean(v));

  return (
    <div className="mt-2 flex flex-wrap items-center gap-1.5 text-[11px] tabular-nums text-gray-400">
      {isFresh && (
        <span className="rounded-md border border-emerald-200 bg-emerald-50 px-1.5 py-0.5 text-[10px] font-semibold tracking-tight text-emerald-700">
          신규
        </span>
      )}
      {parts.map((t, i) => (
        <span key={i} className="flex items-center gap-1.5">
          {i > 0 && <span className="text-gray-200">·</span>}
          {t}
        </span>
      ))}
    </div>
  );
}

function formatBidEnd(iso: string): string {
  const d = new Date(iso);
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${m}.${day}`;
}

function formatDday(iso: string): {
  kind: "closed" | "today" | "soon";
  label: string;
  days: number | null;
} {
  const target = new Date(iso);
  const now = new Date();
  const diffMs = target.getTime() - now.getTime();
  const days = Math.ceil(diffMs / (1000 * 60 * 60 * 24));
  if (days < 0) return { kind: "closed", label: "마감", days: null };
  if (days === 0) return { kind: "today", label: "D-day", days: 0 };
  return { kind: "soon", label: `D-${days}`, days };
}

