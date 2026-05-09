// 공통 응답 포맷 — 백엔드 ApiResponse<T>와 1:1 매핑
export interface ApiResponse<T> {
  success: boolean;
  data: T | null;
  message: string | null;
  timestamp: string;
}

// ─── 공매 목록 관련 ───────────────────────────────────────────────

export type ItemStatus = "ACTIVE" | "FAILED" | "SOLD" | "CANCELLED";

export type SortOption =
  | "BID_END_ASC"
  | "PRICE_ASC"
  | "PRICE_DESC"
  | "REDUCTION_DESC"
  | "FAIL_COUNT_DESC"
  | "CREATED_DESC";

export interface ItemSummary {
  thngNo: string;
  itemName: string;
  sido: string;
  sigungu: string;
  eupMyunDong: string;
  itemAddress: string;
  appraisalPrice: number | null;
  minBidPrice: number | null;
  reductionRate: number | null;
  failCount: number;
  bidStartDt: string; // ISO 8601
  bidEndDt: string; // ISO 8601
  status: ItemStatus;
  thumbnailUrl: string | null;
}

export interface PageMeta {
  currentPage: number;
  size: number;
  totalCount: number;
  totalPages: number;
  hasNext: boolean;
  hasPrev: boolean;
}

export interface ItemListData {
  items: ItemSummary[];
  page: PageMeta;
}

// ─── 공매 상세 관련 ───────────────────────────────────────────────

export interface ItemDetail {
  thngNo: string;
  plnmNo: string;
  itemName: string;
  itemAddress: string;
  sido: string;
  sigungu: string;
  eupMyunDong: string;
  appraisalPrice: number | null;
  minBidPrice: number | null;
  // 백엔드 BigDecimal 직렬화 — JSON number로 내려옴
  reductionRate: number | null;
  // 온비드 부동산 상세 deep link 식별자 (URL 합성용, 일부 매물은 null 가능)
  onbidCltrno?: number | null;
  pbctNo?: number | null;
  pbctCdtnNo?: number | null;
  prptDivCd?: string | null;
  failCount: number;
  bidStartDt: string; // ISO 8601
  bidEndDt: string; // ISO 8601
  status: ItemStatus;
  // 상세 수집 전이면 null
  gdsDetail: string | null;
  // detail_json.potoUrlList 에서 파생. 수집 전이면 빈 배열
  photos: string[];
  detailCollectedAt: string | null;
  // true = 200 (완전 수집), false = 206 (부분 수집 중)
  dataComplete: boolean;
}

// ─── 회차별 일정 ───────────────────────────────────────────────

export interface ScheduleEntry {
  round: number | null;
  bidStartDt: string | null; // ISO
  bidEndDt: string | null; // ISO
  openDt: string | null; // ISO 개찰일시
  status: string; // 한글 (유찰/낙찰/입찰마감/예정 등) 또는 ItemStatus enum 이름
  winningPrice: number | null;
  minBidPrice: number | null;
  bidders: number | null;
}

export interface ScheduleData {
  thngNo: string;
  totalRounds: number;
  rounds: ScheduleEntry[];
}

// ─── 등기권리 / 임대차 / 감정평가 ─────────────────────────────────

export interface RightsItem {
  rightType: string;
  rightHolder: string;
  settledAmount: number | null;
  registeredYmd: string | null;
}

export interface RightsData {
  thngNo: string;
  totalCount: number;
  dataComplete: boolean;
  items: RightsItem[];
}

export interface TenantItem {
  rightType: string;
  tenantName: string;
  depositAmount: number | null;
  monthlyRent: number | null;
  convertedDeposit: number | null;
  confirmedYmd: string | null;
  movedInYmd: string | null;
}

export interface TenantsData {
  thngNo: string;
  totalCount: number;
  dataComplete: boolean;
  items: TenantItem[];
}

export interface AppraisalItem {
  appraiserOrg: string | null;
  appraiser: string | null;
  evaluatedYmd: string | null;
  appraisedAmount: number | null;
  documentUrl: string | null;
}

export interface AppraisalData {
  thngNo: string;
  totalCount: number;
  dataComplete: boolean;
  items: AppraisalItem[];
}

// ─── 지역 코드 관련 ───────────────────────────────────────────────

export interface RegionGroup {
  sido: string;
  sigungus: string[];
}

export interface RegionData {
  regions: RegionGroup[];
}

// ─── 필터/정렬 쿼리 파라미터 ─────────────────────────────────────

export interface ItemListParams {
  sido?: string;
  sigungu?: string;
  minPrice?: number;
  maxPrice?: number;
  failCount?: number;
  status?: ItemStatus;
  sort?: SortOption;
  page?: number;
  size?: number;
}
