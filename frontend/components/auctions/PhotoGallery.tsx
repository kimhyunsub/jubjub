"use client";

import Image from "next/image";
import { useState } from "react";
import { Home } from "lucide-react";
import { resolveApiUrl } from "@/lib/api-client";

interface Props {
  photos: string[]; // 백엔드 proxy path 배열
  itemName: string;
  statusLabel: string;
  statusActive: boolean;
  ddayLabel: string;
  ddayUrgent: boolean;
  ddayClosed: boolean;
}

/**
 * 시안 결 Hero 갤러리.
 *  - 16:9 메인 이미지
 *  - 좌상단 상태 뱃지 / 우상단 D-day 뱃지
 *  - 하단 thumbnail strip (가로 스크롤, 클릭 시 메인 교체)
 *  - 사진 0장이면 회색 placeholder + 아파트 아이콘
 */
export default function PhotoGallery({
  photos,
  itemName,
  statusLabel,
  statusActive,
  ddayLabel,
  ddayUrgent,
  ddayClosed,
}: Props) {
  const [mainIdx, setMainIdx] = useState(0);
  const mainSrc = resolveApiUrl(photos[mainIdx] ?? null);

  return (
    <div>
      <div className="relative aspect-[16/9] w-full overflow-hidden rounded-[12px] border border-gray-200 bg-gray-100">
        {mainSrc ? (
          <Image
            src={mainSrc}
            alt={`${itemName} 사진 ${mainIdx + 1}`}
            fill
            sizes="(max-width: 720px) 100vw, 720px"
            className="object-cover"
            unoptimized
            priority
          />
        ) : (
          <div className="flex h-full w-full items-center justify-center">
            <Home className="h-10 w-10 text-gray-300" strokeWidth={1} />
          </div>
        )}

        {photos.length > 0 && (
          <span className="absolute bottom-2.5 left-1/2 -translate-x-1/2 rounded-full bg-black/40 px-2 py-0.5 text-[11px] font-medium tabular-nums text-white">
            {mainIdx + 1} / {photos.length}
          </span>
        )}

        {/* 상태 뱃지 */}
        <span
          className={
            "absolute left-3 top-3 rounded-md border px-2.5 py-1 text-[11px] font-semibold backdrop-blur-sm " +
            (statusActive
              ? "border-emerald-200 bg-emerald-50/95 text-emerald-700"
              : "border-amber-200 bg-amber-50/95 text-amber-700")
          }
        >
          {statusLabel}
        </span>

        {/* D-day 뱃지 */}
        <span
          className={
            "absolute right-3 top-3 rounded-md border px-2.5 py-1 text-[11px] font-bold tabular-nums backdrop-blur-sm " +
            (ddayClosed
              ? "border-gray-200 bg-gray-100 text-gray-500"
              : ddayUrgent
                ? "border-red-200 bg-red-50/95 text-red-600"
                : "border-gray-200 bg-gray-50/95 text-gray-600")
          }
        >
          {ddayLabel}
        </span>
      </div>

      {/* Thumbnail strip */}
      {photos.length > 1 && (
        <div className="hide-scrollbar mt-2 flex gap-2 overflow-x-auto pb-1">
          {photos.map((path, i) => {
            const src = resolveApiUrl(path);
            const active = mainIdx === i;
            return (
              <button
                key={`${path}-${i}`}
                type="button"
                onClick={() => setMainIdx(i)}
                aria-label={`사진 ${i + 1}`}
                aria-pressed={active}
                className={
                  "relative h-[54px] w-[72px] flex-shrink-0 overflow-hidden rounded-lg transition " +
                  (active
                    ? "border-2 border-emerald-600"
                    : "border border-gray-200 hover:border-gray-300")
                }
              >
                {src ? (
                  <Image
                    src={src}
                    alt={`${itemName} 썸네일 ${i + 1}`}
                    fill
                    sizes="72px"
                    className="object-cover"
                    unoptimized
                  />
                ) : (
                  <div className="flex h-full w-full items-center justify-center bg-gray-50">
                    <Home className="h-4 w-4 text-gray-300" strokeWidth={1} />
                  </div>
                )}
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
}
