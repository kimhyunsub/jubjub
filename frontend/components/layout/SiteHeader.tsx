"use client";

import Link from "next/link";
import { Star } from "lucide-react";
import { useWatchlist } from "@/lib/watchlist";

/**
 * 시안 결 헤더 — sticky, 모바일 우선 polish.
 * 좌: 그린 "D" 사각 로고 + 공매딜스캔 워드마크
 * 우: 즐겨찾기 별 (count 뱃지) + 로그인 (미구현 placeholder)
 */
export default function SiteHeader() {
  const { items } = useWatchlist();
  const count = items.length;

  return (
    <header className="sticky top-0 z-50 border-b border-gray-200 bg-white">
      <div className="mx-auto flex h-[54px] max-w-[760px] items-center justify-between px-5">
        <Link href="/auctions" className="flex items-baseline gap-1.5">
          <span className="flex h-7 w-7 items-center justify-center self-center rounded-lg bg-emerald-600 text-xs font-extrabold tracking-tight text-white">
            D
          </span>
          <span className="text-[18px] font-bold tracking-tight text-gray-900">
            공매딜스캔
          </span>
          <span className="text-[11px] font-medium tracking-tight text-gray-400 max-sm:hidden">
            온비드 공매 매물 스캔
          </span>
        </Link>

        <div className="flex items-center gap-3">
          <Link
            href="/watchlist"
            aria-label="즐겨찾기"
            className="relative p-1 text-gray-400 transition hover:text-emerald-600"
          >
            <Star
              className="h-[18px] w-[18px]"
              fill={count > 0 ? "currentColor" : "none"}
              strokeWidth={1.5}
            />
            {count > 0 && (
              <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-emerald-600 px-1 text-[10px] font-bold leading-none text-white">
                {count}
              </span>
            )}
          </Link>
          <button
            type="button"
            className="cursor-not-allowed rounded-lg border border-emerald-100 bg-emerald-50 px-3.5 py-1.5 text-[13px] font-medium text-emerald-700 opacity-70"
            disabled
            title="로그인 기능 준비 중"
          >
            로그인
          </button>
        </div>
      </div>
    </header>
  );
}
