import { Skeleton } from "@/components/ui/skeleton";
import { Card, CardContent } from "@/components/ui/card";

export default function AuctionDetailLoading() {
  return (
    <div className="min-h-screen bg-gray-50">
      <div className="mx-auto max-w-4xl px-4 py-6 sm:px-6 lg:px-8">
        {/* 상단 내비게이션 스켈레톤 */}
        <div className="mb-6 flex items-center justify-between">
          <Skeleton className="h-8 w-36" />
          <Skeleton className="h-4 w-32" />
        </div>

        {/* 메인 카드 스켈레톤 */}
        <Card className="mb-6">
          <CardContent className="flex flex-col items-center py-16">
            <Skeleton className="mb-4 h-14 w-14 rounded-full" />
            <Skeleton className="mb-2 h-6 w-48" />
            <Skeleton className="mb-1 h-4 w-72" />
            <Skeleton className="h-3 w-80" />
          </CardContent>
        </Card>

        {/* 플레이스홀더 섹션 스켈레톤 */}
        <div className="space-y-4">
          {Array.from({ length: 3 }).map((_, i) => (
            <Card key={i}>
              <CardContent className="py-8">
                <Skeleton className="mb-3 h-4 w-24" />
                <Skeleton className="h-16 w-full rounded-lg" />
              </CardContent>
            </Card>
          ))}
        </div>
      </div>
    </div>
  );
}
