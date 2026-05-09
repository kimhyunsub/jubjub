"use client";

import { useCallback, useState, useTransition } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { ChevronDown } from "lucide-react";
import type { RegionGroup, SortOption } from "@/types/api";

interface FilterBarProps {
  regions: RegionGroup[];
  currentSido: string;
  currentSigungu: string;
  currentMinPrice: string;
  currentMaxPrice: string;
  currentFailCount: string;
  currentActiveOnly: boolean;
  currentSort: SortOption;
}

const SORT_OPTIONS: { value: SortOption; label: string }[] = [
  { value: "BID_END_ASC", label: "마감임박순" },
  { value: "PRICE_ASC", label: "감정가 낮은순" },
  { value: "PRICE_DESC", label: "감정가 높은순" },
  { value: "FAIL_COUNT_DESC", label: "유찰 많은순" },
  { value: "CREATED_DESC", label: "최신 등록순" },
  { value: "REDUCTION_DESC", label: "체감률 높은순" },
];

const FAIL_COUNT_CHIPS = [
  { value: "0", label: "없음" },
  { value: "1", label: "1회+" },
  { value: "2", label: "2회+" },
  { value: "3", label: "3회+" },
];

const DEFAULT_MIN_MAN = 10000; // 1억(만원)
const DEFAULT_MAX_MAN = 100000; // 10억(만원)

function manToWon(manStr: string): string {
  const n = parseInt(manStr, 10);
  if (Number.isNaN(n)) return "";
  return String(n * 10_000);
}
function wonToMan(wonStr: string): string {
  const n = parseInt(wonStr, 10);
  if (Number.isNaN(n)) return "";
  return String(Math.floor(n / 10_000));
}
function isNoMinLimit(minPriceStr: string): boolean {
  return minPriceStr === "0";
}

export default function FilterBar({
  regions,
  currentSido,
  currentSigungu,
  currentMinPrice,
  currentMaxPrice,
  currentFailCount,
  currentActiveOnly,
  currentSort,
}: FilterBarProps) {
  const router = useRouter();
  const searchParams = useSearchParams();
  const [isPending, startTransition] = useTransition();

  const [noMinLimit, setNoMinLimit] = useState<boolean>(
    isNoMinLimit(currentMinPrice)
  );

  const sidoMatch = regions.find((r) => r.sido === currentSido);
  const sigungus = sidoMatch?.sigungus ?? [];

  const buildNewParams = useCallback(
    (updates: Record<string, string>) => {
      const params = new URLSearchParams(searchParams.toString());
      params.set("page", "1");
      Object.entries(updates).forEach(([key, value]) => {
        if (value === "") params.delete(key);
        else params.set(key, value);
      });
      return params.toString();
    },
    [searchParams]
  );

  const navigate = useCallback(
    (updates: Record<string, string>) => {
      const query = buildNewParams(updates);
      startTransition(() => {
        router.push(`/auctions?${query}`);
      });
    },
    [buildNewParams, router]
  );

  const handlePriceApply = (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = e.currentTarget;
    const minInput = form.elements.namedItem("minPrice") as HTMLInputElement;
    const maxInput = form.elements.namedItem("maxPrice") as HTMLInputElement;
    const minWon = noMinLimit ? "0" : manToWon(minInput.value);
    const maxWon = manToWon(maxInput.value);
    navigate({ minPrice: minWon, maxPrice: maxWon });
  };

  const handleNoMinLimitToggle = (checked: boolean) => {
    setNoMinLimit(checked);
    navigate({
      minPrice: checked ? "0" : String(DEFAULT_MIN_MAN * 10_000),
    });
  };

  const handleReset = () => {
    startTransition(() => {
      router.push("/auctions");
    });
  };

  const minPriceMan = isNoMinLimit(currentMinPrice)
    ? "0"
    : currentMinPrice
      ? wonToMan(currentMinPrice)
      : String(DEFAULT_MIN_MAN);
  const maxPriceMan = currentMaxPrice
    ? wonToMan(currentMaxPrice)
    : String(DEFAULT_MAX_MAN);

  return (
    <div className="sticky top-[54px] z-40 -mx-5 border-b border-gray-200 bg-white px-5 py-3">
      <div className="flex flex-wrap items-center gap-2">
        {/* 시도 */}
        <SelectChip
          value={currentSido}
          placeholder="시도 전체"
          onChange={(v) => navigate({ sido: v, sigungu: "" })}
          options={[
            { value: "", label: "시도 전체" },
            ...regions.map((r) => ({ value: r.sido, label: r.sido })),
          ]}
          minWidth={110}
        />

        {/* 시군구 */}
        <SelectChip
          value={currentSigungu}
          placeholder={currentSido ? "시군구 전체" : "시도 먼저"}
          onChange={(v) => navigate({ sigungu: v })}
          disabled={!currentSido}
          options={[
            { value: "", label: "시군구 전체" },
            ...sigungus.map((sg) => ({ value: sg, label: sg })),
          ]}
          minWidth={120}
        />

        {/* 정렬 */}
        <SelectChip
          value={currentSort}
          onChange={(v) => navigate({ sort: v })}
          options={SORT_OPTIONS.map((o) => ({ value: o.value, label: o.label }))}
          minWidth={120}
        />

        {/* 유찰 칩 */}
        <div className="ml-0.5 flex items-center gap-1">
          <span className="mr-0.5 text-[12px] text-gray-400">유찰</span>
          {FAIL_COUNT_CHIPS.map(({ value, label }) => {
            const on = currentFailCount === value;
            return (
              <button
                key={value}
                type="button"
                onClick={() => navigate({ failCount: on ? "" : value })}
                className={
                  "rounded-full border px-2.5 py-1 text-[12px] transition " +
                  (on
                    ? "border-emerald-600 bg-emerald-50 font-semibold text-emerald-700"
                    : "border-gray-200 bg-white text-gray-500 hover:border-gray-300")
                }
              >
                {label}
              </button>
            );
          })}
        </div>

        {/* 진행중만 토글 (우측) */}
        <label className="ml-auto flex cursor-pointer select-none items-center gap-1.5">
          <span
            role="switch"
            aria-checked={currentActiveOnly}
            tabIndex={0}
            onClick={() =>
              navigate({ status: currentActiveOnly ? "" : "ACTIVE" })
            }
            onKeyDown={(e) => {
              if (e.key === " " || e.key === "Enter") {
                e.preventDefault();
                navigate({ status: currentActiveOnly ? "" : "ACTIVE" });
              }
            }}
            className={
              "relative h-5 w-9 rounded-[10px] transition " +
              (currentActiveOnly ? "bg-emerald-600" : "bg-gray-300")
            }
          >
            <span
              className={
                "absolute top-0.5 h-4 w-4 rounded-full bg-white shadow-sm transition-[left] " +
                (currentActiveOnly ? "left-[18px]" : "left-0.5")
              }
            />
          </span>
          <span className="text-[12px] text-gray-500">진행중만</span>
        </label>
      </div>

      {/* 가격 범위 — 두 번째 줄 (시안엔 없지만 공매딜스캔 핵심 기능이라 살림) */}
      <form
        onSubmit={handlePriceApply}
        className="mt-2.5 flex flex-wrap items-center gap-2"
      >
        <span className="text-[12px] text-gray-400">감정가 (만원)</span>
        <input
          name="minPrice"
          type="number"
          defaultValue={minPriceMan}
          key={`min-${noMinLimit ? "no-limit" : minPriceMan}`}
          placeholder="최소"
          className="h-8 w-24 rounded-lg border border-gray-200 bg-white px-2.5 text-[13px] tabular-nums text-gray-700 outline-none transition focus:border-emerald-600 focus:ring-2 focus:ring-emerald-600/15 disabled:opacity-50"
          min={0}
          step={100}
          disabled={noMinLimit}
        />
        <span className="text-gray-400">~</span>
        <input
          name="maxPrice"
          type="number"
          defaultValue={maxPriceMan}
          key={`max-${maxPriceMan}`}
          placeholder="최대"
          className="h-8 w-24 rounded-lg border border-gray-200 bg-white px-2.5 text-[13px] tabular-nums text-gray-700 outline-none transition focus:border-emerald-600 focus:ring-2 focus:ring-emerald-600/15"
          min={0}
          step={100}
        />
        <button
          type="submit"
          className="h-8 rounded-lg border border-emerald-600 px-3 text-[12px] font-medium text-emerald-700 transition hover:bg-emerald-50"
        >
          적용
        </button>
        <label className="ml-1 flex cursor-pointer items-center gap-1 text-[12px] text-gray-500">
          <input
            type="checkbox"
            checked={noMinLimit}
            onChange={(e) => handleNoMinLimitToggle(e.target.checked)}
            className="h-3.5 w-3.5 accent-emerald-600"
          />
          하한 없음
        </label>
        <button
          type="button"
          onClick={handleReset}
          disabled={isPending}
          className="ml-auto text-[12px] text-gray-400 transition hover:text-gray-700"
        >
          필터 초기화
        </button>
      </form>

      {isPending && (
        <p className="mt-1 text-[11px] text-emerald-600">검색 중...</p>
      )}
    </div>
  );
}

/* ── Inner: select chip ─────────────────────────────────── */

function SelectChip({
  value,
  onChange,
  options,
  disabled,
  minWidth = 110,
  placeholder,
}: {
  value: string;
  onChange: (v: string) => void;
  options: { value: string; label: string }[];
  disabled?: boolean;
  minWidth?: number;
  placeholder?: string;
}) {
  return (
    <div className="relative">
      <select
        value={value}
        onChange={(e) => onChange(e.target.value)}
        disabled={disabled}
        aria-label={placeholder}
        style={{ minWidth }}
        className="h-8 cursor-pointer appearance-none rounded-lg border border-gray-200 bg-white px-3 pr-8 text-[13px] font-medium text-gray-700 outline-none transition hover:border-gray-300 focus:border-emerald-600 focus:ring-2 focus:ring-emerald-600/15 disabled:cursor-not-allowed disabled:opacity-50"
      >
        {options.map((o) => (
          <option key={o.value} value={o.value}>
            {o.label}
          </option>
        ))}
      </select>
      <ChevronDown
        className="pointer-events-none absolute right-2 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-gray-400"
        strokeWidth={2}
      />
    </div>
  );
}
