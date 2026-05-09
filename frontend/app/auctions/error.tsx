"use client";

import { useEffect } from "react";
import { Button } from "@/components/ui/button";

interface ErrorProps {
  error: Error & { digest?: string };
  reset: () => void;
}

export default function AuctionsError({ error, reset }: ErrorProps) {
  useEffect(() => {
    // 프로덕션 환경에서 에러 로깅 서비스로 전송 가능
    console.error("[/auctions] 에러 발생:", error);
  }, [error]);

  return (
    <div className="min-h-screen bg-gray-50 flex items-center justify-center">
      <div className="text-center px-4">
        <div className="mb-4 text-5xl">⚠️</div>
        <h2 className="mb-2 text-lg font-semibold text-gray-800">
          데이터를 불러오는 중 오류가 발생했습니다
        </h2>
        <p className="mb-6 text-sm text-gray-500">
          {error.message || "서버 내부 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."}
        </p>
        <Button onClick={reset} size="sm">
          다시 시도
        </Button>
      </div>
    </div>
  );
}
