import Link from "next/link";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { ArrowLeft, SearchX } from "lucide-react";

export default function AuctionNotFound() {
  return (
    <div className="min-h-screen bg-gray-50">
      <div className="mx-auto max-w-4xl px-4 py-6 sm:px-6 lg:px-8">
        <div className="mb-6">
          <Link href="/auctions">
            <Button variant="ghost" size="sm" className="gap-1.5 text-gray-600">
              <ArrowLeft className="h-4 w-4" />
              목록으로 돌아가기
            </Button>
          </Link>
        </div>

        <Card>
          <CardContent className="flex flex-col items-center py-20 text-center">
            <SearchX className="mb-4 h-14 w-14 text-gray-300" />
            <h1 className="mb-2 text-lg font-semibold text-gray-700">
              물건을 찾을 수 없습니다
            </h1>
            <p className="mb-6 text-sm text-gray-500">
              요청하신 공매 물건이 존재하지 않거나 삭제되었습니다.
            </p>
            <Link href="/auctions">
              <Button size="sm">공매 목록 보기</Button>
            </Link>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
