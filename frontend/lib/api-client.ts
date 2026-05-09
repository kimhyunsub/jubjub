import type {
  ApiResponse,
  AppraisalData,
  ItemDetail,
  ItemListData,
  ItemListParams,
  RegionData,
  RightsData,
  ScheduleData,
  TenantsData,
} from "@/types/api";

const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL;

if (!API_BASE_URL) {
  throw new Error("NEXT_PUBLIC_API_BASE_URL 환경변수가 설정되지 않았습니다.");
}

/**
 * 백엔드가 내려준 path 또는 절대 URL을 브라우저가 호출할 수 있는 절대 URL로 변환.
 *  - "/api/v1/..." 같은 path → API_BASE_URL prefix
 *  - "https://..." 절대 URL → 그대로
 *  - null/undefined/빈 문자열 → null
 */
export function resolveApiUrl(
  pathOrUrl: string | null | undefined
): string | null {
  if (!pathOrUrl) return null;
  if (/^https?:\/\//i.test(pathOrUrl)) return pathOrUrl;
  return `${API_BASE_URL}${pathOrUrl}`;
}

// ─── 공통 fetch 헬퍼 ─────────────────────────────────────────────

async function apiFetch<T>(
  path: string,
  init?: RequestInit
): Promise<ApiResponse<T>> {
  const url = `${API_BASE_URL}${path}`;
  const res = await fetch(url, init);

  // HTTP 레벨 에러도 JSON 파싱 시도 (백엔드가 400/500도 공통 포맷으로 내림)
  const json: unknown = await res.json().catch(() => null);

  if (json === null) {
    throw new Error(`API 응답을 파싱할 수 없습니다. (status: ${res.status})`);
  }

  return json as ApiResponse<T>;
}

// ─── 공매 목록 조회 ───────────────────────────────────────────────

export async function fetchItemList(
  params: ItemListParams
): Promise<ApiResponse<ItemListData>> {
  const searchParams = new URLSearchParams();

  if (params.sido) searchParams.set("sido", params.sido);
  if (params.sigungu) searchParams.set("sigungu", params.sigungu);
  if (params.minPrice !== undefined)
    searchParams.set("minPrice", String(params.minPrice));
  if (params.maxPrice !== undefined)
    searchParams.set("maxPrice", String(params.maxPrice));
  if (params.failCount !== undefined)
    searchParams.set("failCount", String(params.failCount));
  if (params.status) searchParams.set("status", params.status);
  if (params.sort) searchParams.set("sort", params.sort);
  if (params.page !== undefined) searchParams.set("page", String(params.page));
  if (params.size !== undefined) searchParams.set("size", String(params.size));

  const query = searchParams.toString();
  const path = `/api/v1/items${query ? `?${query}` : ""}`;

  return apiFetch<ItemListData>(path, {
    // 목록은 30초 revalidate — 실시간성과 캐시 균형
    next: { revalidate: 30 },
  });
}

// ─── 공매 상세 조회 ───────────────────────────────────────────────

export interface ItemDetailResult {
  status: number;
  body: ApiResponse<ItemDetail>;
}

/**
 * GET /api/v1/items/{thngNo}
 *
 * 상세는 목록과 달리 HTTP 상태 코드가 의미를 가짐:
 *  - 200 완전 수집 (dataComplete=true)
 *  - 206 부분 수집 중 (dataComplete=false) — 배너 노출
 *  - 404 미존재 — 호출자가 notFound() 호출
 *
 * 그래서 ApiResponse 만 반환하지 않고 status 도 함께 돌려준다.
 */
export async function fetchItemDetail(
  thngNo: string
): Promise<ItemDetailResult> {
  const url = `${API_BASE_URL}/api/v1/items/${encodeURIComponent(thngNo)}`;
  const res = await fetch(url, {
    // 상세는 60초 revalidate — 수집 주기와 균형
    next: { revalidate: 60 },
  });

  const json: unknown = await res.json().catch(() => null);
  if (json === null) {
    throw new Error(`API 응답을 파싱할 수 없습니다. (status: ${res.status})`);
  }

  return { status: res.status, body: json as ApiResponse<ItemDetail> };
}

// ─── 등기권리 / 임대차 / 감정평가 ─────────────────────────────────

export async function fetchItemRights(
  thngNo: string
): Promise<ApiResponse<RightsData>> {
  return apiFetch<RightsData>(
    `/api/v1/items/${encodeURIComponent(thngNo)}/rights`,
    { next: { revalidate: 60 } }
  );
}

export async function fetchItemTenants(
  thngNo: string
): Promise<ApiResponse<TenantsData>> {
  return apiFetch<TenantsData>(
    `/api/v1/items/${encodeURIComponent(thngNo)}/tenants`,
    { next: { revalidate: 60 } }
  );
}

export async function fetchItemAppraisal(
  thngNo: string
): Promise<ApiResponse<AppraisalData>> {
  return apiFetch<AppraisalData>(
    `/api/v1/items/${encodeURIComponent(thngNo)}/appraisal`,
    { next: { revalidate: 60 } }
  );
}

export async function fetchItemSchedule(
  thngNo: string
): Promise<ApiResponse<ScheduleData>> {
  return apiFetch<ScheduleData>(
    `/api/v1/items/${encodeURIComponent(thngNo)}/schedule`,
    { next: { revalidate: 60 } }
  );
}

// ─── 지역 코드 조회 ───────────────────────────────────────────────

export async function fetchRegions(): Promise<ApiResponse<RegionData>> {
  return apiFetch<RegionData>("/api/v1/codes/regions", {
    // 지역 코드는 24시간 캐시 (명세 준수)
    next: { revalidate: 86400 },
  });
}
