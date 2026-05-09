"use client";

import { useCallback, useSyncExternalStore } from "react";
import type { ItemSummary } from "@/types/api";

/**
 * 즐겨찾기 저장 포맷.
 * ItemSummary 전체를 스냅샷으로 저장 → 백엔드 재호출 없이 목록 렌더 가능.
 * 가격/D-day 등은 저장 시점 기준이며 상세 페이지 진입 시 최신화됨.
 */
export interface WatchlistItem extends ItemSummary {
  savedAt: string; // ISO 8601
}

const STORAGE_KEY = "jubjub:watchlist:v1";
const STORAGE_EVENT = "jubjub:watchlist:changed";
const EMPTY: WatchlistItem[] = [];

// ─── 스냅샷 캐시 ────────────────────────────────────────────────────
// useSyncExternalStore 는 getSnapshot 이 매번 같은 참조를 돌려주길 요구.
// localStorage 원본 문자열이 바뀔 때만 새 배열을 파싱해 캐시한다.

let cachedRaw: string | null = null;
let cachedSnapshot: WatchlistItem[] = EMPTY;

function parse(raw: string | null): WatchlistItem[] {
  if (!raw) return EMPTY;
  try {
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as WatchlistItem[]) : EMPTY;
  } catch {
    return EMPTY;
  }
}

function readStorage(): WatchlistItem[] {
  if (typeof window === "undefined") return EMPTY;
  const raw = window.localStorage.getItem(STORAGE_KEY);
  if (raw !== cachedRaw) {
    cachedRaw = raw;
    cachedSnapshot = parse(raw);
  }
  return cachedSnapshot;
}

function writeStorage(items: WatchlistItem[]): void {
  if (typeof window === "undefined") return;
  const serialized = JSON.stringify(items);
  window.localStorage.setItem(STORAGE_KEY, serialized);
  cachedRaw = serialized;
  cachedSnapshot = items;
  // 같은 탭 내에서는 storage 이벤트가 안 터지므로 커스텀 이벤트로 통지
  window.dispatchEvent(new CustomEvent(STORAGE_EVENT));
}

// ─── 순수 함수 API ─────────────────────────────────────────────────

export function isInWatchlist(thngNo: string): boolean {
  return readStorage().some((i) => i.thngNo === thngNo);
}

export function addToWatchlist(item: ItemSummary): void {
  const current = readStorage();
  if (current.some((i) => i.thngNo === item.thngNo)) return;
  const next: WatchlistItem = { ...item, savedAt: new Date().toISOString() };
  writeStorage([next, ...current]);
}

export function removeFromWatchlist(thngNo: string): void {
  const current = readStorage();
  writeStorage(current.filter((i) => i.thngNo !== thngNo));
}

export function toggleWatchlist(item: ItemSummary): boolean {
  if (isInWatchlist(item.thngNo)) {
    removeFromWatchlist(item.thngNo);
    return false;
  }
  addToWatchlist(item);
  return true;
}

// ─── React 훅 (useSyncExternalStore 기반) ──────────────────────────

function subscribe(callback: () => void): () => void {
  window.addEventListener("storage", callback);
  window.addEventListener(STORAGE_EVENT, callback);
  return () => {
    window.removeEventListener("storage", callback);
    window.removeEventListener(STORAGE_EVENT, callback);
  };
}

function getServerSnapshot(): WatchlistItem[] {
  return EMPTY;
}

/**
 * 즐겨찾기 상태 구독 훅.
 * SSR / 초기 클라이언트 렌더: 빈 배열 (getServerSnapshot).
 * 하이드레이션 후: localStorage 실제 값으로 자동 재렌더.
 * 두 단계 모두 빈 배열에서 시작하므로 hydration mismatch 없음.
 */
export function useWatchlist(): {
  items: WatchlistItem[];
  isSaved: (thngNo: string) => boolean;
  toggle: (item: ItemSummary) => boolean;
  remove: (thngNo: string) => void;
} {
  const items = useSyncExternalStore(subscribe, readStorage, getServerSnapshot);

  const isSaved = useCallback(
    (thngNo: string) => items.some((i) => i.thngNo === thngNo),
    [items]
  );

  const toggle = useCallback((item: ItemSummary) => toggleWatchlist(item), []);
  const remove = useCallback((thngNo: string) => removeFromWatchlist(thngNo), []);

  return { items, isSaved, toggle, remove };
}
