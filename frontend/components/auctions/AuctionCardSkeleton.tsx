import { Skeleton } from "@/components/ui/skeleton";

/** 가로형 카드 시안 결 스켈레톤. */
export default function AuctionCardSkeleton() {
  return (
    <div className="flex overflow-hidden rounded-xl border border-gray-200 bg-white max-sm:flex-col">
      <Skeleton className="h-[150px] w-[200px] flex-shrink-0 rounded-none max-sm:h-[140px] max-sm:w-full" />
      <div className="flex min-w-0 flex-1 flex-col justify-center gap-2 px-4 py-3.5">
        <Skeleton className="h-4 w-3/4" />
        <Skeleton className="h-3 w-1/2" />
        <div className="mt-2 flex gap-4">
          <div className="space-y-1">
            <Skeleton className="h-2.5 w-10" />
            <Skeleton className="h-4 w-16" />
          </div>
          <div className="space-y-1">
            <Skeleton className="h-2.5 w-12" />
            <Skeleton className="h-4 w-16" />
          </div>
        </div>
        <Skeleton className="mt-1 h-2.5 w-32" />
      </div>
    </div>
  );
}
