"use client";

import { Share2 } from "lucide-react";
import { toast } from "sonner";

interface Props {
  itemName: string;
  thngNo: string;
}

/**
 * 매물 공유 버튼.
 *  - 모바일: navigator.share 로 시스템 공유 시트 (카톡/메시지/SNS 등)
 *  - 데스크톱 / Web Share 미지원: 클립보드 링크 복사 + 토스트
 */
export default function ShareButton({ itemName, thngNo }: Props) {
  const handleShare = async () => {
    const url =
      typeof window !== "undefined"
        ? `${window.location.origin}/auctions/${encodeURIComponent(thngNo)}`
        : `/auctions/${encodeURIComponent(thngNo)}`;
    const title = `${itemName} — 공매딜스캔`;

    // Web Share API 우선 (모바일 카톡/iMessage 등 시스템 공유)
    if (typeof navigator !== "undefined" && navigator.share) {
      try {
        await navigator.share({ title, text: title, url });
        return;
      } catch (e) {
        // 사용자 취소(AbortError)면 토스트도 띄우지 않음
        if ((e as Error)?.name === "AbortError") return;
        // 그 외 실패 시 fallback 으로 클립보드
      }
    }

    // 클립보드 fallback
    try {
      await navigator.clipboard.writeText(url);
      toast.success("매물 링크가 복사되었어요");
    } catch {
      toast.error("공유에 실패했어요");
    }
  };

  return (
    <button
      type="button"
      onClick={handleShare}
      aria-label="매물 공유"
      className="p-1 text-gray-400 transition hover:text-emerald-600"
    >
      <Share2 className="h-[18px] w-[18px]" strokeWidth={1.5} />
    </button>
  );
}
