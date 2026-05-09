"use client";

import { Heart, Star } from "lucide-react";
import { useWatchlist } from "@/lib/watchlist";
import type { ItemSummary } from "@/types/api";

interface Props {
  item: ItemSummary;
  /**
   * overlay: 카드 썸네일 위 떠 있는 원형 버튼(아이콘만).
   * inline:  헤더/툴바에 들어가는 텍스트 포함 버튼.
   * corner:  목록 카드 우상단 별 아이콘(시안 결, 그린 톤).
   */
  variant?: "overlay" | "inline" | "corner";
}

export default function WatchButton({ item, variant = "overlay" }: Props) {
  const { isSaved, toggle } = useWatchlist();
  const saved = isSaved(item.thngNo);

  const handleClick = (e: React.MouseEvent<HTMLButtonElement>) => {
    // 카드 전체를 감싼 <Link> 로의 이벤트 전파/이동 차단
    e.preventDefault();
    e.stopPropagation();
    toggle(item);
  };

  const label = saved ? "즐겨찾기 해제" : "즐겨찾기 추가";

  if (variant === "overlay") {
    return (
      <button
        type="button"
        aria-label={label}
        aria-pressed={saved}
        onClick={handleClick}
        className="flex h-8 w-8 items-center justify-center rounded-full bg-white/90 text-gray-600 shadow-sm backdrop-blur-sm transition hover:bg-white hover:text-red-500"
      >
        <Heart
          className="h-4 w-4"
          fill={saved ? "currentColor" : "none"}
          strokeWidth={2}
          color={saved ? "#ef4444" : "currentColor"}
        />
      </button>
    );
  }

  if (variant === "corner") {
    return (
      <button
        type="button"
        aria-label={label}
        aria-pressed={saved}
        onClick={handleClick}
        className="flex-shrink-0 -mt-0.5 p-0.5 text-gray-300 transition hover:text-emerald-600"
      >
        <Star
          className="h-[18px] w-[18px]"
          fill={saved ? "#059669" : "none"}
          stroke={saved ? "#059669" : "currentColor"}
          strokeWidth={1.5}
        />
      </button>
    );
  }

  return (
    <button
      type="button"
      aria-label={label}
      aria-pressed={saved}
      onClick={handleClick}
      className={
        "inline-flex items-center gap-1.5 rounded-md border px-3 py-1.5 text-sm font-medium transition " +
        (saved
          ? "border-red-200 bg-red-50 text-red-600 hover:bg-red-100"
          : "border-gray-200 bg-white text-gray-600 hover:bg-gray-50")
      }
    >
      <Heart
        className="h-4 w-4"
        fill={saved ? "currentColor" : "none"}
        strokeWidth={2}
      />
      {saved ? "저장됨" : "즐겨찾기"}
    </button>
  );
}
