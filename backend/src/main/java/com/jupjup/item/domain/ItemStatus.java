package com.jupjup.item.domain;

/**
 * 공매 물건 상태.
 *
 * <ul>
 *   <li>{@code ACTIVE}    — 진행중. 목록 노출.</li>
 *   <li>{@code FAILED}    — 유찰. 목록 노출.</li>
 *   <li>{@code SOLD}      — 낙찰. 통계용 보관.</li>
 *   <li>{@code CANCELLED} — 취소. 통계용 보관.</li>
 *   <li>{@code EXPIRED}   — 입찰 마감 후 결과 미반영. 새벽 배치가 ACTIVE → EXPIRED 로 전이.
 *       이후 입찰결과 수집(BidHistory)이 도착하면 SOLD/CANCELLED 로 갱신될 수 있다.</li>
 * </ul>
 */
public enum ItemStatus {
    ACTIVE,
    FAILED,
    SOLD,
    CANCELLED,
    EXPIRED
}
