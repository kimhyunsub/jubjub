import { Suspense } from "react";
import type { Metadata } from "next";
import { fetchItemList, fetchRegions } from "@/lib/api-client";
import AuctionCardSkeleton from "@/components/auctions/AuctionCardSkeleton";
import FilterBar from "@/components/auctions/FilterBar";
import LoadMoreList from "@/components/auctions/LoadMoreList";
import type { ItemListParams, ItemStatus, SortOption } from "@/types/api";

export const metadata: Metadata = {
  title: "공매 목록",
  description: "법원경매 말고 공매만 — 감정가 1~10억대 아파트 공매 물건",
};

// Next.js App Router: searchParams는 서버 컴포넌트에서 직접 접근 가능
interface AuctionsPageProps {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}

function getStringParam(
  params: Record<string, string | string[] | undefined>,
  key: string
): string {
  const v = params[key];
  return Array.isArray(v) ? v[0] ?? "" : v ?? "";
}

function getNumberParam(
  params: Record<string, string | string[] | undefined>,
  key: string
): number | undefined {
  const str = getStringParam(params, key);
  if (!str) return undefined;
  const n = parseInt(str, 10);
  return isNaN(n) ? undefined : n;
}

function getSortParam(
  params: Record<string, string | string[] | undefined>
): SortOption {
  const v = getStringParam(params, "sort");
  const allowed: SortOption[] = [
    "BID_END_ASC",
    "PRICE_ASC",
    "PRICE_DESC",
    "REDUCTION_DESC",
    "FAIL_COUNT_DESC",
    "CREATED_DESC",
  ];
  return (allowed.includes(v as SortOption) ? v : "BID_END_ASC") as SortOption;
}

async function AuctionList({
  listParams,
}: {
  listParams: ItemListParams;
}) {
  const response = await fetchItemList(listParams);

  if (!response.success || !response.data) {
    throw new Error(response.message ?? "목록 조회에 실패했습니다.");
  }

  const { items, page } = response.data;

  if (items.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center py-20 text-center">
        <div className="mb-3 text-4xl">🔍</div>
        <p className="text-base font-medium text-gray-700">
          조건에 맞는 물건이 없습니다
        </p>
        <p className="mt-1 text-sm text-gray-400">
          필터 조건을 변경하거나 초기화해 보세요
        </p>
      </div>
    );
  }

  // 필터/정렬 변경 시 LoadMoreList 가 강제 리마운트 되도록 listParams 직렬화 키 사용.
  // page 만 다른 호출은 같은 마운트 안에서 누적 append.
  const remountKey = JSON.stringify({ ...listParams, page: undefined });

  return (
    <LoadMoreList
      key={remountKey}
      initialItems={items}
      initialPage={page}
      listParams={listParams}
    />
  );
}

function AuctionListSkeleton() {
  return (
    <>
      <div className="my-3.5 h-4 w-24 animate-pulse rounded bg-gray-200" />
      <div className="flex flex-col gap-3 pb-8">
        {Array.from({ length: 6 }).map((_, i) => (
          <AuctionCardSkeleton key={i} />
        ))}
      </div>
    </>
  );
}

export default async function AuctionsPage({ searchParams }: AuctionsPageProps) {
  const params = await searchParams;

  // ─── URL 파라미터 파싱 ────────────────────────────────────────
  const sido = getStringParam(params, "sido");
  const sigungu = getStringParam(params, "sigungu");
  const minPrice = getNumberParam(params, "minPrice");
  const maxPrice = getNumberParam(params, "maxPrice");
  const failCount = getNumberParam(params, "failCount");
  const sort = getSortParam(params);
  const statusRaw = getStringParam(params, "status");
  // 진행중만 보기 토글 — 그 외 값은 무시(=전체: ACTIVE+FAILED)
  const status: ItemStatus | undefined = statusRaw === "ACTIVE" ? "ACTIVE" : undefined;
  const page = getNumberParam(params, "page") ?? 1;

  const listParams: ItemListParams = {
    ...(sido && { sido }),
    ...(sigungu && sido && { sigungu }), // sigungu는 sido와 함께만 전달
    ...(minPrice !== undefined && { minPrice }),
    ...(maxPrice !== undefined && { maxPrice }),
    ...(failCount !== undefined && { failCount }),
    ...(status && { status }),
    sort,
    page,
    size: 20,
  };

  // ─── 지역 코드 병렬 조회 (24h 캐시) ──────────────────────────
  const regionsResponse = await fetchRegions();
  const regions = regionsResponse.success && regionsResponse.data
    ? regionsResponse.data.regions
    : [];

  return (
    <div className="min-h-screen bg-white">
      <main className="mx-auto max-w-[760px] px-5">
        {/* 타이틀 */}
        <div className="pb-1 pt-6">
          <h1 className="text-[20px] font-bold tracking-tight text-gray-900">
            아파트 공매 매물
          </h1>
          <p className="mt-1 flex flex-wrap items-center gap-1.5 text-[13px] text-gray-400">
            <span className="rounded-md border border-emerald-200 bg-emerald-50 px-1.5 py-0.5 text-[11px] font-semibold text-emerald-700">
              공매 전용
            </span>
            법원경매 X · 감정가 1~10억대 아파트
          </p>
        </div>

        {/* 필터 바 (sticky) */}
        <Suspense>
          <FilterBar
            regions={regions}
            currentSido={sido}
            currentSigungu={sigungu}
            currentMinPrice={minPrice !== undefined ? String(minPrice) : ""}
            currentMaxPrice={maxPrice !== undefined ? String(maxPrice) : ""}
            currentFailCount={failCount !== undefined ? String(failCount) : ""}
            currentActiveOnly={status === "ACTIVE"}
            currentSort={sort}
          />
        </Suspense>

        {/* 목록 */}
        <Suspense fallback={<AuctionListSkeleton />}>
          <AuctionList listParams={listParams} />
        </Suspense>
      </main>
    </div>
  );
}
