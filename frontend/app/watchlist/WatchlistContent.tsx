"use client";

import Link from "next/link";
import { Heart } from "lucide-react";
import AuctionCard from "@/components/auctions/AuctionCard";
import { Button } from "@/components/ui/button";
import { useWatchlist } from "@/lib/watchlist";

export default function WatchlistContent() {
  const { items } = useWatchlist();

  return (
    <div className="min-h-screen bg-gray-50">
      <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
        <div className="mb-6">
          <h1 className="flex items-center gap-2 text-xl font-bold text-gray-900 sm:text-2xl">
            <Heart className="h-5 w-5 text-red-500" fill="currentColor" />
            즐겨찾기
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            이 브라우저에 저장된 관심 물건 · 저장 시점 기준 정보
          </p>
        </div>

        {items.length === 0 ? (
          <EmptyState />
        ) : (
          <>
            <p className="mb-4 text-sm text-gray-500">
              총 <strong className="text-gray-800">{items.length}</strong>건
            </p>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
              {items.map((it) => (
                <AuctionCard key={it.thngNo} item={it} />
              ))}
            </div>
          </>
        )}
      </div>
    </div>
  );
}

function EmptyState() {
  return (
    <div className="flex flex-col items-center justify-center rounded-lg border border-dashed border-gray-200 bg-white py-20 text-center">
      <Heart className="mb-3 h-10 w-10 text-gray-300" />
      <p className="text-base font-medium text-gray-700">
        아직 저장한 물건이 없습니다
      </p>
      <p className="mt-1 text-sm text-gray-400">
        목록에서 하트를 눌러 관심 물건을 저장해 보세요
      </p>
      <Link href="/auctions" className="mt-6">
        <Button size="sm">공매 목록 보기</Button>
      </Link>
    </div>
  );
}
