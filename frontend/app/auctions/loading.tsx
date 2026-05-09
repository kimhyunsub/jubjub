import AuctionCardSkeleton from "@/components/auctions/AuctionCardSkeleton";

export default function AuctionsLoading() {
  return (
    <div className="min-h-screen bg-gray-50">
      <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
        {/* 헤더 스켈레톤 */}
        <div className="mb-6">
          <div className="h-7 w-40 rounded bg-gray-200 animate-pulse mb-2" />
          <div className="h-4 w-56 rounded bg-gray-200 animate-pulse" />
        </div>

        {/* 필터 바 스켈레톤 */}
        <div className="mb-6 h-24 rounded-xl border border-gray-200 bg-white animate-pulse" />

        {/* 카드 그리드 스켈레톤 */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
          {Array.from({ length: 8 }).map((_, i) => (
            <AuctionCardSkeleton key={i} />
          ))}
        </div>
      </div>
    </div>
  );
}
