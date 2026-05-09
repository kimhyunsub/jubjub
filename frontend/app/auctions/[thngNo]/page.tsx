import Image from "next/image";
import Link from "next/link";
import { notFound } from "next/navigation";
import type { Metadata } from "next";
import { ArrowLeft, ExternalLink, Home, AlertTriangle } from "lucide-react";
import WatchButton from "@/components/auctions/WatchButton";
import PhotoGallery from "@/components/auctions/PhotoGallery";
import ShareButton from "@/components/auctions/ShareButton";
import {
  fetchItemAppraisal,
  fetchItemDetail,
  fetchItemRights,
  fetchItemSchedule,
  fetchItemTenants,
  resolveApiUrl,
} from "@/lib/api-client";
import {
  formatDate,
  formatDday,
  formatKoreanPrice,
  formatYmd,
} from "@/lib/format";
import type {
  AppraisalItem,
  ItemDetail,
  ItemSummary,
  RightsItem,
  ScheduleEntry,
  TenantItem,
} from "@/types/api";

interface Props {
  params: Promise<{ thngNo: string }>;
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { thngNo } = await params;

  try {
    const { status, body } = await fetchItemDetail(thngNo);
    if (status === 404 || !body.success || !body.data) {
      return {
        title: "물건을 찾을 수 없습니다",
        robots: { index: false, follow: false },
      };
    }
    const item = body.data;
    const price =
      item.minBidPrice != null && item.minBidPrice > 0
        ? `${formatKoreanPrice(item.minBidPrice)}원`
        : "-";
    const ratePart =
      item.reductionRate != null && item.reductionRate > 0
        ? ` · 감정가 대비 ${item.reductionRate.toFixed(1)}%`
        : "";
    const description = `${item.itemAddress} · 최저입찰가 ${price}${ratePart}`;
    return {
      title: item.itemName,
      description,
      openGraph: {
        title: `${item.itemName} — 공매딜스캔`,
        description,
        type: "article",
      },
    };
  } catch {
    return { title: "공매 물건" };
  }
}

export default async function AuctionDetailPage({ params }: Props) {
  const { thngNo } = await params;

  const { status, body } = await fetchItemDetail(thngNo);
  if (status === 404 || !body.success || !body.data) {
    notFound();
  }

  const item = body.data;
  const partial = !item.dataComplete;

  // 회차/권리/임대/감정 병렬 조회. detail 미수집 상태면 회차만 호출 (부분 데이터로 진행 회차 1개 노출 가능).
  const [scheduleRes, rightsRes, tenantsRes, appraisalRes] = await Promise.all([
    fetchItemSchedule(thngNo).catch(() => null),
    item.dataComplete ? fetchItemRights(thngNo).catch(() => null) : Promise.resolve(null),
    item.dataComplete ? fetchItemTenants(thngNo).catch(() => null) : Promise.resolve(null),
    item.dataComplete ? fetchItemAppraisal(thngNo).catch(() => null) : Promise.resolve(null),
  ]);

  const rounds = scheduleRes?.data?.rounds ?? [];
  const rights = rightsRes?.data?.items ?? [];
  const tenants = tenantsRes?.data?.items ?? [];
  const appraisals = appraisalRes?.data?.items ?? [];

  // Item.minBidPrice 는 신규 등록(회차 미생성) 물건이 99.8% NULL.
  // schedule rounds 에 회차별 minBidPrice 가 합성되어 있으니 가장 최근 회차 값으로 fallback.
  const latestRoundMinBid = rounds
    .filter((r) => r.minBidPrice != null && r.minBidPrice > 0)
    .sort((a, b) => (b.round ?? 0) - (a.round ?? 0))[0]?.minBidPrice ?? null;
  const displayMinBid =
    item.minBidPrice != null && item.minBidPrice > 0
      ? item.minBidPrice
      : latestRoundMinBid;
  // 체감률도 minBid fallback 에 맞춰 재계산
  const displayReductionRate =
    item.reductionRate != null && item.reductionRate > 0
      ? item.reductionRate
      : displayMinBid != null && item.appraisalPrice
        ? Math.round((displayMinBid / item.appraisalPrice) * 1000) / 10
        : null;

  const dDay = formatDday(item.bidEndDt);
  const isUrgent =
    dDay !== "마감" &&
    (dDay === "D-day" || ["D-1", "D-2", "D-3"].includes(dDay));
  const isClosed = dDay === "마감";

  // 온비드 부동산 상세 deep link.
  // 5개 식별자 모두 있어야 동작하는 mvmnCltrDtl.do 패턴.
  // bid_history 가 있는 매물은 V6 + backfill 로 채워졌고, 신규 매물은 다음 LIST 트리거 시 채워진다.
  const onbidUrl = buildOnbidUrl(item);
  const isDeepLink = onbidUrl !== "https://www.onbid.co.kr/";

  return (
    <div className="min-h-screen bg-white">
      {/* ── Top Nav (페이지 안에서 sub-nav 역할) ── */}
      <nav className="sticky top-[54px] z-40 border-b border-gray-200 bg-white">
        <div className="mx-auto flex h-[50px] max-w-[720px] items-center justify-between px-5">
          <Link
            href="/auctions"
            className="flex items-center gap-1.5 text-[13px] font-medium text-gray-500 transition hover:text-gray-700"
          >
            <ArrowLeft className="h-4 w-4" />
            목록으로
          </Link>
          <div className="flex items-center gap-2">
            <WatchButton item={toSummary(item)} variant="corner" />
            <ShareButton itemName={item.itemName} thngNo={item.thngNo} />
          </div>
        </div>
      </nav>

      <main className="mx-auto max-w-[720px] px-5 pb-24">
        {/* ── 부분 수집 배너 ── */}
        {partial && (
          <div className="mt-4 flex items-center gap-2 rounded-[10px] border border-amber-200 bg-amber-50 px-3.5 py-2.5 text-[12px] text-amber-700 animate-[fadeIn_400ms]">
            <AlertTriangle className="h-4 w-4 flex-shrink-0" />
            현재 일부 정보를 수집 중입니다
          </div>
        )}

        {/* ── Hero Gallery ── */}
        <div className="mt-4">
          <PhotoGallery
            photos={item.photos}
            itemName={item.itemName}
            statusLabel={
              item.status === "ACTIVE"
                ? "진행중"
                : item.status === "FAILED"
                  ? "유찰"
                  : item.status === "SOLD"
                    ? "낙찰"
                    : "취소"
            }
            statusActive={item.status === "ACTIVE"}
            ddayLabel={dDay}
            ddayUrgent={isUrgent}
            ddayClosed={isClosed}
          />
        </div>

        {/* ── Title Block ── */}
        <header className="mt-6">
          <h1 className="text-[20px] font-bold leading-snug tracking-tight text-gray-900">
            {item.itemName}
          </h1>
          <p className="mt-1.5 text-[13px] leading-relaxed text-gray-700">
            {item.itemAddress}
          </p>
          <div className="mt-3 flex flex-wrap gap-1.5">
            <Chip
              tone={item.status === "ACTIVE" ? "emerald" : "amber"}
              label={
                item.status === "ACTIVE"
                  ? "진행중"
                  : item.status === "FAILED"
                    ? "유찰"
                    : item.status === "SOLD"
                      ? "낙찰"
                      : "취소"
              }
            />
            <Chip tone="gray" label={`유찰 ${item.failCount}회`} />
            {scheduleRes?.data?.totalRounds != null && (
              <Chip tone="gray" label={`총 ${scheduleRes.data.totalRounds}회차`} />
            )}
          </div>
        </header>

        {/* ── Price Summary Card ── */}
        <section className="mt-6 rounded-[14px] border border-gray-200 bg-gray-50 p-5">
          <div className="grid grid-cols-3 gap-4 max-sm:grid-cols-1 max-sm:gap-3">
            <div>
              <div className="mb-1 text-[11px] text-gray-400">감정가</div>
              <div className="text-[20px] font-bold tabular-nums tracking-tight text-gray-700">
                {item.appraisalPrice != null
                  ? `${formatKoreanPrice(item.appraisalPrice)}원`
                  : "-"}
              </div>
            </div>
            <div>
              <div className="mb-1 text-[11px] text-gray-400">최저입찰가</div>
              {displayMinBid != null ? (
                <div className="text-[22px] font-extrabold tabular-nums tracking-tight text-emerald-600">
                  {formatKoreanPrice(displayMinBid)}원
                </div>
              ) : (
                <div className="mt-1 text-[14px] text-gray-400">회차 미생성</div>
              )}
            </div>
            <div>
              <div className="mb-1 text-[11px] text-gray-400">체감률</div>
              <div
                className={`text-[22px] font-extrabold tabular-nums ${reductionTextClass(displayReductionRate)}`}
              >
                {displayReductionRate != null
                  ? `${displayReductionRate.toFixed(1)}%`
                  : "—"}
              </div>
            </div>
          </div>

          <div className="mt-4 flex flex-wrap gap-x-6 gap-y-1.5 border-t border-gray-200 pt-3.5">
            <div>
              <span className="text-[11px] text-gray-400">입찰 개시</span>
              <span className="ml-2 text-[13px] tabular-nums text-gray-700">
                {formatDate(item.bidStartDt)}
              </span>
            </div>
            <div>
              <span className="text-[11px] text-gray-400">입찰 마감</span>
              <span
                className={`ml-2 text-[13px] tabular-nums ${isUrgent ? "font-semibold text-red-600" : "text-gray-700"}`}
              >
                {formatDate(item.bidEndDt)}
              </span>
            </div>
          </div>

          <div className="mt-4">
            <a
              href={onbidUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="flex w-full items-center justify-center gap-1.5 rounded-[10px] bg-emerald-600 py-3 text-[14px] font-semibold text-white transition hover:bg-emerald-700"
            >
              {isDeepLink ? "온비드에서 입찰하기" : "온비드에서 검색하기"}
              <ExternalLink className="h-3.5 w-3.5" />
            </a>
            {!isDeepLink && (
              <p className="mt-2 text-center text-[11px] text-gray-400">
                온비드에서 물건관리번호{" "}
                <span className="font-medium tabular-nums text-gray-600">
                  {item.thngNo}
                </span>
                {" "}로 검색하세요
              </p>
            )}
          </div>
        </section>

        {/* ── 회차별 일정 ── */}
        <Section label="일정" title="회차별 공매 일정">
          {rounds.length > 0 ? (
            <RoundsTable rounds={rounds} />
          ) : (
            <EmptyState message="회차 정보가 없습니다." />
          )}
        </Section>

        {/* ── 물건 상세 설명 ── */}
        <Section label="상세" title="물건 상세 설명">
          {item.gdsDetail ? (
            <p className="whitespace-pre-wrap text-[13px] leading-relaxed text-gray-700">
              {item.gdsDetail}
            </p>
          ) : (
            <EmptyState message="상세 설명이 아직 수집되지 않았습니다." />
          )}
        </Section>

        {/* ── 등기 권리 관계 ── */}
        <Section label="권리" title="등기 권리 관계">
          {item.dataComplete ? (
            rights.length > 0 ? (
              <RightsTable items={rights} />
            ) : (
              <EmptyState message="등록된 권리 관계가 없습니다." />
            )
          ) : (
            <EmptyState message="권리 관계 정보를 수집 중입니다." />
          )}
        </Section>

        {/* ── 임대차 정보 ── */}
        <Section label="임대차" title="임대차 정보">
          {item.dataComplete ? (
            tenants.length > 0 ? (
              <TenantsTable items={tenants} />
            ) : (
              <EmptyState message="임대차 정보가 없습니다." />
            )
          ) : (
            <EmptyState message="임대차 정보를 수집 중입니다." />
          )}
        </Section>

        {/* ── 감정평가 이력 ── */}
        <Section label="감정평가" title="감정평가 이력">
          {item.dataComplete ? (
            appraisals.length > 0 ? (
              <AppraisalTable items={appraisals} />
            ) : (
              <EmptyState message="감정평가 정보가 없습니다." />
            )
          ) : (
            <EmptyState message="감정평가 정보를 수집 중입니다." />
          )}
        </Section>
      </main>

      {/* ── Footer ── */}
      <footer className="border-t border-gray-200 py-5">
        <div className="mx-auto max-w-[720px] px-5 text-center">
          <p className="text-[11px] text-gray-400">
            데이터 출처: 한국자산관리공사 온비드 공공데이터 (data.go.kr)
          </p>
          <p className="mt-1 text-[11px] text-gray-300">
            © 2026 공매딜스캔 · DealScan. 투자 판단의 책임은 이용자에게 있습니다.
          </p>
        </div>
      </footer>

      {/* ── Mobile Sticky Bottom CTA ── */}
      <div className="fixed inset-x-0 bottom-0 z-40 border-t border-gray-200 bg-white px-4 py-2.5 sm:hidden">
        <div className="flex items-center justify-between gap-3">
          <div className="min-w-0">
            <div className="text-[11px] text-gray-400">최저입찰가</div>
            <div className="text-[18px] font-extrabold tabular-nums tracking-tight text-emerald-600">
              {displayMinBid != null ? formatKoreanPrice(displayMinBid) : "미정"}
            </div>
          </div>
          <a
            href={onbidUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="flex flex-shrink-0 items-center gap-1 rounded-[10px] bg-emerald-600 px-6 py-3 text-[14px] font-semibold text-white"
          >
            {isDeepLink ? "입찰하기" : "온비드 검색"}
            <ExternalLink className="h-3.5 w-3.5" />
          </a>
        </div>
      </div>
    </div>
  );
}

/* ─── Sub components ─────────────────────────────────────────────── */

function Section({
  label,
  title,
  children,
}: {
  label?: string;
  title: string;
  children: React.ReactNode;
}) {
  return (
    <section className="mt-8">
      {label && (
        <div className="mb-1 text-[11px] font-semibold uppercase tracking-[0.04em] text-emerald-600">
          {label}
        </div>
      )}
      <h2 className="mb-3.5 text-[16px] font-bold tracking-tight text-gray-900">
        {title}
      </h2>
      {children}
    </section>
  );
}

function EmptyState({ message }: { message: string }) {
  return (
    <div className="rounded-[10px] border border-dashed border-gray-200 px-4 py-6 text-center">
      <p className="text-[13px] text-gray-400">{message}</p>
    </div>
  );
}

function Chip({
  label,
  tone,
}: {
  label: string;
  tone: "emerald" | "amber" | "gray";
}) {
  const cls =
    tone === "emerald"
      ? "border-emerald-200 bg-emerald-50 text-emerald-700"
      : tone === "amber"
        ? "border-amber-200 bg-amber-50 text-amber-700"
        : "border-gray-200 bg-gray-50 text-gray-500";
  return (
    <span
      className={`rounded-md border px-2.5 py-1 text-[11px] font-semibold ${cls}`}
    >
      {label}
    </span>
  );
}

function RoundsTable({ rounds }: { rounds: ScheduleEntry[] }) {
  return (
    <div className="overflow-x-auto">
      <table className="jup-table w-full border-collapse text-[13px]">
        <thead>
          <tr>
            {["회차", "개찰일", "상태", "최저입찰가", "응찰"].map((h) => (
              <th
                key={h}
                className="whitespace-nowrap border-b border-gray-200 px-3 py-2.5 text-left text-[12px] font-semibold text-gray-500"
              >
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rounds.map((r, i) => {
            const isProgress =
              r.status === "ACTIVE" ||
              r.status === "진행중" ||
              r.status === "예정" === false && r.openDt != null && r.winningPrice == null && r.bidders == null;
            const isExpected = r.status === "예정" || r.status === "FAILED";
            const isFailed = r.status === "유찰" || r.status === "FAILED";
            const isSold = r.status === "낙찰" || r.status === "SOLD";

            const statusTone = isSold
              ? "border-emerald-200 bg-emerald-50 text-emerald-700"
              : isFailed
                ? "border-amber-200 bg-amber-50 text-amber-700"
                : isProgress
                  ? "border-emerald-200 bg-emerald-50 text-emerald-700"
                  : "border-gray-200 bg-gray-50 text-gray-400";

            return (
              <tr key={i}>
                <td
                  className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 text-[13px] font-semibold text-gray-700"
                  data-label="회차"
                >
                  {r.round != null ? `${r.round}회차` : "-"}
                </td>
                <td
                  className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums text-gray-700"
                  data-label="개찰일"
                >
                  {r.openDt
                    ? formatDate(r.openDt)
                    : r.bidEndDt
                      ? formatDate(r.bidEndDt)
                      : "-"}
                </td>
                <td
                  className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5"
                  data-label="상태"
                >
                  <span
                    className={`rounded-md border px-2 py-0.5 text-[11px] font-semibold ${statusTone}`}
                  >
                    {translateStatus(r.status)}
                  </span>
                </td>
                <td
                  className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums"
                  data-label="최저입찰가"
                >
                  {r.minBidPrice != null && r.minBidPrice > 0 ? (
                    <span className="font-semibold text-gray-700">
                      {formatKoreanPrice(r.minBidPrice)}원
                    </span>
                  ) : (
                    <span className="text-gray-300">—</span>
                  )}
                </td>
                <td
                  className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums text-gray-700"
                  data-label="응찰"
                >
                  {r.bidders != null ? `${r.bidders}명` : "—"}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

function RightsTable({ items }: { items: RightsItem[] }) {
  return (
    <div className="overflow-x-auto">
      <table className="jup-table w-full border-collapse text-[13px]">
        <thead>
          <tr>
            {["권리종류", "권리자", "금액", "등기일자"].map((h) => (
              <th
                key={h}
                className="whitespace-nowrap border-b border-gray-200 px-3 py-2.5 text-left text-[12px] font-semibold text-gray-500"
              >
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {items.map((r, i) => (
            <tr key={i}>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 text-gray-700" data-label="권리종류">
                {r.rightType}
              </td>
              <td className="border-b border-gray-100 px-3 py-2.5 text-gray-700" data-label="권리자">
                {r.rightHolder}
              </td>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums font-semibold text-gray-700" data-label="금액">
                {r.settledAmount != null
                  ? `${formatKoreanPrice(r.settledAmount)}원`
                  : "-"}
              </td>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums text-gray-700" data-label="등기일자">
                {formatYmd(r.registeredYmd)}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function TenantsTable({ items }: { items: TenantItem[] }) {
  return (
    <div className="overflow-x-auto">
      <table className="jup-table w-full border-collapse text-[13px]">
        <thead>
          <tr>
            {["권리종류", "임차인", "보증금", "월세", "환산", "전입", "확정"].map((h) => (
              <th
                key={h}
                className="whitespace-nowrap border-b border-gray-200 px-3 py-2.5 text-left text-[12px] font-semibold text-gray-500"
              >
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {items.map((t, i) => (
            <tr key={i}>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 text-gray-700" data-label="권리종류">
                {t.rightType}
              </td>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 text-gray-700" data-label="임차인">
                {t.tenantName}
              </td>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums font-semibold text-gray-700" data-label="보증금">
                {t.depositAmount != null ? `${formatKoreanPrice(t.depositAmount)}원` : "-"}
              </td>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums text-gray-700" data-label="월세">
                {t.monthlyRent != null && t.monthlyRent > 0
                  ? `${formatKoreanPrice(t.monthlyRent)}원`
                  : "—"}
              </td>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums text-gray-700" data-label="환산">
                {t.convertedDeposit != null ? `${formatKoreanPrice(t.convertedDeposit)}원` : "-"}
              </td>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums text-gray-700" data-label="전입">
                {formatYmd(t.movedInYmd)}
              </td>
              <td className="whitespace-nowrap border-b border-gray-100 px-3 py-2.5 tabular-nums text-gray-700" data-label="확정">
                {formatYmd(t.confirmedYmd)}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function AppraisalTable({ items }: { items: AppraisalItem[] }) {
  return (
    <table className="jup-table w-full table-fixed border-collapse text-[13px]">
      <thead>
        <tr>
          {["감정기관", "감정인", "평가일", "감정금액", "평가서"].map((h) => (
            <th
              key={h}
              className="border-b border-gray-200 px-2 py-2.5 text-left text-[12px] font-semibold text-gray-500"
            >
              {h}
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {items.map((a, i) => (
          <tr key={i}>
            <td
              className="break-keep border-b border-gray-100 px-2 py-2.5 text-gray-700"
              data-label="감정기관"
            >
              {a.appraiserOrg ?? "-"}
            </td>
            <td
              className="break-keep border-b border-gray-100 px-2 py-2.5 text-gray-700"
              data-label="감정인"
            >
              {a.appraiser ?? "-"}
            </td>
            <td
              className="border-b border-gray-100 px-2 py-2.5 tabular-nums text-gray-700"
              data-label="평가일"
            >
              {formatYmd(a.evaluatedYmd)}
            </td>
            <td
              className="border-b border-gray-100 px-2 py-2.5 tabular-nums font-semibold text-gray-700"
              data-label="감정금액"
            >
              {a.appraisedAmount != null
                ? `${formatKoreanPrice(a.appraisedAmount)}원`
                : "-"}
            </td>
            <td className="border-b border-gray-100 px-2 py-2.5" data-label="평가서">
              {a.documentUrl ? (
                <a
                  href={a.documentUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-0.5 text-[12px] font-medium text-emerald-600 hover:underline"
                >
                  보기
                  <ExternalLink className="h-3 w-3" />
                </a>
              ) : (
                <span className="text-gray-300">—</span>
              )}
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

/**
 * 온비드 부동산 상세 deep link 합성.
 *
 *   https://www.onbid.co.kr/op/cltrpbancinf/cltrdtl/CltrDtlController/mvmnCltrDtl.do
 *     ?cltrScrnGrpCd=0001
 *     &cltrPrptDivCd={prptDivCd}
 *     &onbidCltrno={onbidCltrno}
 *     &onbidPbancNo={plnmNo}
 *     &pbctNo={pbctNo}
 *     &pbctCdtnNo={pbctCdtnNo}
 *
 * 5개 식별자 중 하나라도 비면 메인 페이지로 fallback.
 */
function buildOnbidUrl(item: ItemDetail): string {
  const ids = {
    cltrPrptDivCd: item.prptDivCd,
    onbidCltrno: item.onbidCltrno,
    onbidPbancNo: item.plnmNo,
    pbctNo: item.pbctNo,
    pbctCdtnNo: item.pbctCdtnNo,
  };
  const allPresent = Object.values(ids).every(
    (v) => v != null && v !== "" && v !== 0
  );
  if (!allPresent) return "https://www.onbid.co.kr/";

  const params = new URLSearchParams({
    cltrScrnGrpCd: "0001",
    cltrPrptDivCd: String(ids.cltrPrptDivCd),
    onbidCltrno: String(ids.onbidCltrno),
    onbidPbancNo: String(ids.onbidPbancNo),
    pbctNo: String(ids.pbctNo),
    pbctCdtnNo: String(ids.pbctCdtnNo),
  });
  return `https://www.onbid.co.kr/op/cltrpbancinf/cltrdtl/CltrDtlController/mvmnCltrDtl.do?${params.toString()}`;
}

function reductionTextClass(rate: number | null): string {
  if (rate == null || rate <= 0) return "text-gray-400";
  if (rate <= 50) return "text-red-600";
  if (rate <= 70) return "text-orange-500";
  return "text-gray-600";
}

function translateStatus(s: string): string {
  switch (s) {
    case "ACTIVE":
      return "진행중";
    case "FAILED":
      return "유찰";
    case "SOLD":
      return "낙찰";
    case "CANCELLED":
      return "취소";
    case "EXPIRED":
      return "마감";
    default:
      return s;
  }
}

function toSummary(d: ItemDetail): ItemSummary {
  return {
    thngNo: d.thngNo,
    itemName: d.itemName,
    sido: d.sido,
    sigungu: d.sigungu,
    eupMyunDong: d.eupMyunDong,
    itemAddress: d.itemAddress,
    appraisalPrice: d.appraisalPrice,
    minBidPrice: d.minBidPrice,
    reductionRate: d.reductionRate,
    failCount: d.failCount,
    bidStartDt: d.bidStartDt,
    bidEndDt: d.bidEndDt,
    status: d.status,
    thumbnailUrl: null,
  };
}
