"use client";

import { useState } from "react";
import { flushSync } from "react-dom";
import AuctionCard from "@/components/auctions/AuctionCard";
import { fetchItemList } from "@/lib/api-client";
import type { ItemListParams, ItemSummary, PageMeta } from "@/types/api";

interface Props {
  initialItems: ItemSummary[];
  initialPage: PageMeta;
  listParams: ItemListParams;
}

/**
 * 페이지네이션 대신 "더 보기" 패턴.
 * 첫 페이지는 SSR(서버 컴포넌트)에서 받아오고, 추가 페이지만 클라이언트에서 append.
 * 필터/정렬 변경 시 부모에서 key prop 으로 강제 리마운트 → 자동 초기화.
 */
export default function LoadMoreList({
  initialItems,
  initialPage,
  listParams,
}: Props) {
  const [items, setItems] = useState<ItemSummary[]>(initialItems);
  const [currentPage, setCurrentPage] = useState<number>(
    initialPage.currentPage
  );
  const [hasNext, setHasNext] = useState<boolean>(initialPage.hasNext);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleLoadMore = async () => {
    // flushSync — React 18+ batching 에서 await 전에 isLoading=true 가 화면에 commit 됨을 보장.
    flushSync(() => {
      setError(null);
      setIsLoading(true);
    });
    // 응답이 너무 빠르면(<50ms) 인디케이터가 깜빡임으로 지나가니 최소 표시 시간 보장.
    const MIN_LOADING_MS = 500;
    const startedAt = Date.now();
    try {
      const nextPage = currentPage + 1;
      const res = await fetchItemList({ ...listParams, page: nextPage });
      if (!res.success || !res.data) {
        setError(res.message ?? "더 보기에 실패했습니다.");
        return;
      }
      const elapsed = Date.now() - startedAt;
      if (elapsed < MIN_LOADING_MS) {
        await new Promise((r) => setTimeout(r, MIN_LOADING_MS - elapsed));
      }
      // 1) 카드부터 atomic commit (isLoading 은 그대로 true 유지 → spinner 계속 표시).
      flushSync(() => {
        setItems((prev) => [...prev, ...res.data!.items]);
        setCurrentPage(res.data!.page.currentPage);
        setHasNext(res.data!.page.hasNext);
      });
      // 2) 새 카드가 실제로 paint 될 때까지 기다림 (double rAF — 첫 rAF=layout, 두번째=paint 후).
      await new Promise<void>((r) =>
        requestAnimationFrame(() =>
          requestAnimationFrame(() => r())
        )
      );
      // 3) 카드 그려진 다음에 spinner 끔.
      setIsLoading(false);
    } catch (e) {
      setError(
        e instanceof Error ? e.message : "알 수 없는 오류가 발생했습니다."
      );
      setIsLoading(false);
    }
  };

  return (
    <>
      <div className="flex items-baseline gap-1 pb-2 pt-3.5">
        <span className="text-[13px] font-semibold text-gray-700 tabular-nums">
          총 {initialPage.totalCount.toLocaleString("ko-KR")}건
        </span>
        <span className="text-[12px] text-gray-400">
          · 표시 {items.length.toLocaleString("ko-KR")}건
        </span>
      </div>

      <div className="flex flex-col gap-3 pb-8">
        {items.map((item, idx) => (
          <AuctionCard
            key={item.thngNo}
            item={item}
            index={idx}
            // 첫 SSR 카드에만 fade-in stagger 적용. 추가 페이지는 즉시 노출.
            animateIn={idx < initialItems.length}
          />
        ))}
      </div>

      {hasNext && (
        <div className="pb-12 text-center">
          <button
            type="button"
            onClick={handleLoadMore}
            disabled={isLoading}
            aria-busy={isLoading}
            className="inline-flex min-w-[160px] items-center justify-center gap-2.5 rounded-[10px] border border-emerald-600 bg-white px-10 py-3 text-[14px] font-semibold text-emerald-700 transition hover:bg-emerald-50 disabled:cursor-not-allowed disabled:bg-emerald-50/60"
          >
            <span
              aria-hidden
              style={{
                display: isLoading ? "inline-block" : "none",
                width: 18,
                height: 18,
                border: "3px solid #a7f3d0",
                borderTopColor: "#059669",
                borderRadius: "9999px",
                animation: "jupjub-spin 0.7s linear infinite",
              }}
            />
            <span>{isLoading ? "불러오는 중" : "더 보기"}</span>
          </button>
        </div>
      )}

      {error && (
        <p className="mt-3 text-center text-sm text-red-500" role="alert">
          {error}
        </p>
      )}
    </>
  );
}
