"use client";

import { useEffect } from "react";
import Link from "next/link";
import { AlertTriangle } from "lucide-react";
import { Button } from "@/components/ui/button";

interface Props {
  error: Error & { digest?: string };
  reset: () => void;
}

export default function AppError({ error, reset }: Props) {
  useEffect(() => {
    // 서버 로그로 보낼 수 있도록 콘솔에 남김. 운영 환경에서는 Sentry 등으로 교체.
    console.error("[app/error]", error);
  }, [error]);

  return (
    <div className="min-h-[60vh] flex items-center justify-center px-4">
      <div className="w-full max-w-md text-center">
        <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-full bg-red-50">
          <AlertTriangle className="h-6 w-6 text-red-500" />
        </div>
        <h1 className="text-lg font-semibold text-gray-900">
          일시적인 오류가 발생했습니다
        </h1>
        <p className="mt-2 text-sm text-gray-500">
          잠시 후 다시 시도해 주세요. 문제가 반복되면 관리자에게 문의해 주세요.
        </p>
        {error.digest && (
          <p className="mt-3 font-mono text-xs text-gray-400">
            ref: {error.digest}
          </p>
        )}
        <div className="mt-6 flex justify-center gap-2">
          <Button size="sm" onClick={reset}>
            다시 시도
          </Button>
          <Link href="/auctions">
            <Button size="sm" variant="outline">
              공매 목록으로
            </Button>
          </Link>
        </div>
      </div>
    </div>
  );
}
