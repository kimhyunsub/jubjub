"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { useTransition } from "react";
import { Button } from "@/components/ui/button";
import type { PageMeta } from "@/types/api";

interface PaginationProps {
  page: PageMeta;
}

export default function Pagination({ page }: PaginationProps) {
  const router = useRouter();
  const searchParams = useSearchParams();
  const [isPending, startTransition] = useTransition();

  const navigateTo = (targetPage: number) => {
    const params = new URLSearchParams(searchParams.toString());
    params.set("page", String(targetPage));
    startTransition(() => {
      router.push(`/auctions?${params.toString()}`);
    });
  };

  if (page.totalPages <= 1) return null;

  // 표시할 페이지 번호 범위 계산 (최대 5개)
  const delta = 2;
  const left = Math.max(1, page.currentPage - delta);
  const right = Math.min(page.totalPages, page.currentPage + delta);
  const pageNumbers: number[] = [];
  for (let i = left; i <= right; i++) {
    pageNumbers.push(i);
  }

  return (
    <nav
      className="flex items-center justify-center gap-1 py-6"
      aria-label="페이지 이동"
    >
      {/* 처음 */}
      {left > 1 && (
        <>
          <Button
            variant="outline"
            size="sm"
            onClick={() => navigateTo(1)}
            disabled={isPending}
            className="h-8 w-8 p-0 text-xs"
          >
            1
          </Button>
          {left > 2 && (
            <span className="px-1 text-gray-400 text-sm">···</span>
          )}
        </>
      )}

      {/* 이전 */}
      <Button
        variant="outline"
        size="sm"
        onClick={() => navigateTo(page.currentPage - 1)}
        disabled={!page.hasPrev || isPending}
        className="h-8 px-2 text-xs"
        aria-label="이전 페이지"
      >
        ‹ 이전
      </Button>

      {/* 페이지 번호 */}
      {pageNumbers.map((num) => (
        <Button
          key={num}
          variant={num === page.currentPage ? "default" : "outline"}
          size="sm"
          onClick={() => navigateTo(num)}
          disabled={num === page.currentPage || isPending}
          className="h-8 w-8 p-0 text-xs"
          aria-current={num === page.currentPage ? "page" : undefined}
        >
          {num}
        </Button>
      ))}

      {/* 다음 */}
      <Button
        variant="outline"
        size="sm"
        onClick={() => navigateTo(page.currentPage + 1)}
        disabled={!page.hasNext || isPending}
        className="h-8 px-2 text-xs"
        aria-label="다음 페이지"
      >
        다음 ›
      </Button>

      {/* 마지막 */}
      {right < page.totalPages && (
        <>
          {right < page.totalPages - 1 && (
            <span className="px-1 text-gray-400 text-sm">···</span>
          )}
          <Button
            variant="outline"
            size="sm"
            onClick={() => navigateTo(page.totalPages)}
            disabled={isPending}
            className="h-8 w-8 p-0 text-xs"
          >
            {page.totalPages}
          </Button>
        </>
      )}

      {isPending && <span className="ml-2 text-xs text-blue-500">로딩 중...</span>}
    </nav>
  );
}
