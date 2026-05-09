package com.jupjup.scheduler;

import com.jupjup.bid.domain.BidHistory;
import com.jupjup.bid.repository.BidHistoryRepository;
import com.jupjup.infra.onbid.ApiQuotaManager;
import com.jupjup.infra.onbid.OnbidApiClient;
import com.jupjup.infra.onbid.dto.OnbidApiResponse;
import com.jupjup.infra.onbid.dto.OnbidBidResultRaw;
import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.infra.onbid.dto.OnbidItemRaw;
import com.jupjup.infra.onbid.exception.ApiQuotaExceededException;
import com.jupjup.infra.onbid.exception.OnbidApiException;
import com.jupjup.item.domain.Item;
import com.jupjup.item.repository.ItemRepository;
import com.jupjup.scheduler.domain.CollectLog;
import com.jupjup.scheduler.repository.CollectLogRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 온비드 데이터 수집 서비스.
 *
 * <p>스케줄러({@link ItemCollectScheduler})에서 호출하며,
 * 수동 트리거({@code /api/v1/admin/collect/trigger})에서도 호출된다.</p>
 *
 * <p>온비드 API 호출은 {@link OnbidApiClient} 를 통해서만 수행한다.</p>
 *
 * <p>트랜잭션 설계:
 * <ul>
 *   <li>아이템 upsert: {@link #upsertItemsInTx(List)} — 프록시 호출로 트랜잭션 적용, 페이지 단위 커밋</li>
 *   <li>CollectLog 저장: {@link #saveLog(CollectLog)} — REQUIRES_NEW, 실패 시에도 로그 보존</li>
 * </ul>
 * </p>
 */
@Slf4j
@Service
public class ItemCollectService {

    private static final int  PAGE_SIZE       = 100;
    private static final long LIST_SLEEP_MS   = 500L;
    private static final long DETAIL_SLEEP_MS = 200L;

    /**
     * 입찰결과 수집 시 조회할 재산유형코드 — 압류/국유/기타일반/공유/금융권담보/유입/수탁/공공개발/파산.
     * 콤마 구분 복수 지정 (가이드 08 §1.2.3).
     */
    private static final String BID_PRPT_DIV_CDS  = "0002,0003,0005,0006,0007,0008,0010,0011,0013";

    /** 입찰결과 수집 시 개찰일 조회 범위 — 매일 실행 기준 최근 7일. */
    private static final int    BID_LOOKBACK_DAYS = 7;

    private final OnbidApiClient        onbidApiClient;
    private final ItemRepository        itemRepository;
    private final BidHistoryRepository  bidHistoryRepository;
    private final CollectLogRepository  collectLogRepository;
    private final ApiQuotaManager       quotaManager;
    private final CacheManager          cacheManager;

    /**
     * 자기 자신을 프록시로 주입받아 @Transactional 메서드를 우회 없이 호출.
     * @Lazy 로 순환 의존성 해결.
     */
    private final ItemCollectService self;

    public ItemCollectService(
            OnbidApiClient onbidApiClient,
            ItemRepository itemRepository,
            BidHistoryRepository bidHistoryRepository,
            CollectLogRepository collectLogRepository,
            ApiQuotaManager quotaManager,
            CacheManager cacheManager,
            @Lazy ItemCollectService self) {
        this.onbidApiClient       = onbidApiClient;
        this.itemRepository       = itemRepository;
        this.bidHistoryRepository = bidHistoryRepository;
        this.collectLogRepository = collectLogRepository;
        this.quotaManager         = quotaManager;
        this.cacheManager         = cacheManager;
        this.self                 = self;
    }

    // ----------------------------------------------------------------
    // 목록 수집
    // ----------------------------------------------------------------

    /**
     * 아파트 공매 전체 목록 수집 (upsert).
     *
     * <ul>
     *   <li>신규: INSERT, status=ACTIVE, detailCollected=false</li>
     *   <li>기존: status/minBidPrice/failCount/입찰일자 업데이트</li>
     * </ul>
     *
     * @return 수집된 총 건수
     */
    public int collectApartmentList() {
        CollectLog clog = CollectLog.start("APARTMENT_LIST");
        self.saveLog(clog);

        int totalCollected = 0;

        try {
            for (int page = 1; ; page++) {
                try {
                    quotaManager.checkQuota();
                } catch (ApiQuotaExceededException e) {
                    log.warn("목록 수집: 할당량 초과로 page={} 에서 중단. 수집 건수={}", page, totalCollected);
                    break;
                }

                OnbidApiResponse<List<OnbidItemRaw>> response =
                        onbidApiClient.fetchApartmentList(page, PAGE_SIZE);

                List<OnbidItemRaw> items = response.getItem();

                if (page == 1) {
                    log.info("온비드 아파트 목록 총 건수: {} (페이지 크기: {})",
                            response.getTotalCount(), PAGE_SIZE);
                }

                if (items == null || items.isEmpty()) {
                    log.info("목록 수집 완료: page={} 에서 빈 응답, 종료", page);
                    break;
                }

                self.upsertItemsInTx(items);
                totalCollected += items.size();
                log.debug("목록 수집 진행: page={}, 수집건수={}, 누계={}", page, items.size(), totalCollected);

                if (isLastPage(response)) break;
                sleepQuietly(LIST_SLEEP_MS);
            }

            clog.success(totalCollected);
            log.info("아파트 목록 수집 완료: 총 {}건, 잔여할당량={}", totalCollected, quotaManager.getQuotaLeft());

        } catch (Exception e) {
            clog.fail(e.getMessage());
            log.error("아파트 목록 수집 실패", e);
            throw e;
        } finally {
            self.saveLog(clog);
        }

        return totalCollected;
    }

    // ----------------------------------------------------------------
    // 상세 수집
    // ----------------------------------------------------------------

    /**
     * 상세 미수집 물건에 대해 상세 API 호출 후 업데이트.
     *
     * <p>{@code detail_collected = false} 인 ACTIVE/FAILED 물건 대상.</p>
     *
     * @return 성공 수집 건수
     */
    @Transactional
    public int collectPendingDetails() {
        CollectLog clog = CollectLog.start("ITEM_DETAIL");
        self.saveLog(clog);

        List<Item> pending = itemRepository.findPendingDetailItems();
        log.info("상세 수집 대상: {}건", pending.size());

        int successCount = 0;
        int failCount    = 0;

        for (Item item : pending) {
            try {
                quotaManager.checkQuota();
            } catch (ApiQuotaExceededException e) {
                log.warn("상세 수집: 할당량 초과로 중단. 성공={}, 실패={}", successCount, failCount);
                break;
            }

            try {
                OnbidApiResponse<List<OnbidItemDetailRaw>> response =
                        onbidApiClient.fetchItemDetail(item.getThngNo());

                // 차세대 상세는 cltrMngNo 의 모든 회차(pbctNsq)를 배열로 반환 → 첫 회차(가장 임박한 차수)를 사용.
                List<OnbidItemDetailRaw> rounds = response.getItem();
                OnbidItemDetailRaw detail = (rounds == null || rounds.isEmpty()) ? null : rounds.get(0);
                if (detail != null) {
                    item.updateDetail(detail);
                    evictItemDetailCache(item.getThngNo());
                    successCount++;
                    log.debug("상세 수집 성공: thngNo={} (회차 {}건 중 첫번째)",
                            item.getThngNo(), rounds.size());
                } else {
                    // 외부 API 가 빈 응답 → 영구 스킵 마킹.
                    item.markDetailUnavailable();
                    log.warn("상세 수집: 응답 데이터 없음 — thngNo={} → 영구 스킵 마킹", item.getThngNo());
                    failCount++;
                }
                sleepQuietly(DETAIL_SLEEP_MS);

            } catch (OnbidApiException e) {
                failCount++;
                if (e.isPermanent()) {
                    item.markDetailUnavailable();
                    log.warn("상세 수집: 영구 결손 — thngNo={} → 스킵 마킹: {}",
                            item.getThngNo(), e.getMessage());
                } else {
                    log.warn("상세 수집 실패 (재시도) — thngNo={}: {}",
                            item.getThngNo(), e.getMessage());
                }
            } catch (Exception e) {
                failCount++;
                log.warn("상세 수집 실패 — thngNo={}: {}", item.getThngNo(), e.getMessage());
            }
        }

        clog.success(successCount);
        self.saveLog(clog);

        log.info("상세 수집 완료: 성공={}건, 실패={}건, 잔여할당량={}",
                successCount, failCount, quotaManager.getQuotaLeft());
        return successCount;
    }

    // ----------------------------------------------------------------
    // 만료 처리
    // ----------------------------------------------------------------

    /**
     * 입찰 마감이 지난 ACTIVE 물건을 EXPIRED 로 일괄 전이.
     *
     * <p>스케줄러가 새벽에 호출. 외부 API 호출 없음, DB UPDATE 한 번이라
     * 할당량과 무관. 이후 {@link #collectBidHistory()} 가 입찰결과를 가져오면
     * EXPIRED → SOLD/CANCELLED 로 갱신된다.</p>
     *
     * @return 전이된 행 수
     */
    @Transactional
    public int expireOverdueItems() {
        int updated = itemRepository.expireOverdueActiveItems();
        if (updated > 0) {
            log.info("ACTIVE → EXPIRED 전이 완료: {}건", updated);
            // 상세/목록/지역 드롭다운 모두 영향 — 일괄 무효화.
            // 갯수가 200~300 수준이므로 전체 evict 가 비용·정확성 면에서 안전.
            for (String name : List.of("itemDetail", "items", "regions")) {
                Cache cache = cacheManager.getCache(name);
                if (cache != null) {
                    cache.clear();
                }
            }
        }
        return updated;
    }

    // ----------------------------------------------------------------
    // 입찰이력 수집
    // ----------------------------------------------------------------

    /**
     * 차세대 입찰결과 목록(15157252)을 페이징 조회하여 {@link BidHistory} 로 upsert.
     *
     * <p>자연 키 {@code (thngNo, pbctNo, bidRound)} 로 중복 제어한다.
     * {@code pbctStatNm} 이 낙찰/취소이면 대응 {@link Item#status} 를 함께 갱신한다.</p>
     *
     * @return upsert 된 입찰이력 row 수
     */
    public int collectBidHistory() {
        CollectLog clog = CollectLog.start("BID_HISTORY");
        self.saveLog(clog);

        java.time.LocalDate today      = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        java.time.LocalDate startDate  = today.minusDays(BID_LOOKBACK_DAYS);
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd");
        String opbdDtStart = startDate.format(fmt);
        String opbdDtEnd   = today.format(fmt);

        log.info("입찰이력 수집 시작: prptDivCd={}, opbd={}~{}", BID_PRPT_DIV_CDS, opbdDtStart, opbdDtEnd);

        int totalCollected = 0;

        try {
            for (int page = 1; ; page++) {
                try {
                    quotaManager.checkQuota();
                } catch (ApiQuotaExceededException e) {
                    log.warn("입찰이력 수집: 할당량 초과로 page={} 에서 중단. 누계={}", page, totalCollected);
                    break;
                }

                OnbidApiResponse<List<OnbidBidResultRaw>> response =
                        onbidApiClient.fetchBidResultList(
                                page, PAGE_SIZE, BID_PRPT_DIV_CDS, opbdDtStart, opbdDtEnd);

                List<OnbidBidResultRaw> items = response.getItem();

                if (page == 1) {
                    log.info("온비드 입찰결과 총 건수: {} (페이지 크기: {})",
                            response.getTotalCount(), PAGE_SIZE);
                }

                if (items == null || items.isEmpty()) {
                    log.info("입찰이력 수집 완료: page={} 에서 빈 응답, 종료", page);
                    break;
                }

                self.upsertBidHistoryInTx(items);
                totalCollected += items.size();
                log.debug("입찰이력 수집 진행: page={}, 수집건수={}, 누계={}",
                        page, items.size(), totalCollected);

                if (isLastPageBid(response)) break;
                sleepQuietly(LIST_SLEEP_MS);
            }

            clog.success(totalCollected);
            log.info("입찰이력 수집 완료: 총 {}건, 잔여할당량={}", totalCollected, quotaManager.getQuotaLeft());

        } catch (Exception e) {
            clog.fail(e.getMessage());
            log.error("입찰이력 수집 실패", e);
            throw e;
        } finally {
            self.saveLog(clog);
        }

        return totalCollected;
    }

    public void collectCodes() {
        log.info("코드 수집: Phase 2 구현 예정");
    }

    // ----------------------------------------------------------------
    // 트랜잭션 분리 메서드 (프록시 경유 필수)
    // ----------------------------------------------------------------

    /**
     * 페이지 단위 upsert. 페이지마다 독립 트랜잭션으로 커밋한다.
     * 같은 클래스의 다른 메서드에서 호출 시 반드시 {@code self.} 로 접근할 것.
     */
    @Transactional
    public void upsertItemsInTx(List<OnbidItemRaw> raws) {
        // 차세대 API 는 같은 cltrMngNo 를 회차/순번별로 여러 row 로 반환한다 (pbctNsq, pbctsn).
        // 페이지 내 cltrMngNo 단위로 dedup — 마지막 등장 row 만 사용.
        Map<String, OnbidItemRaw> dedup = new LinkedHashMap<>();
        for (OnbidItemRaw raw : raws) {
            String key = raw.getCltrMngNo();
            if (key == null || key.isBlank()) {
                log.warn("cltrMngNo 없는 항목 skip: name={}", raw.getOnbidCltrNm());
                continue;
            }
            dedup.put(key, raw);
        }
        if (dedup.isEmpty()) return;

        Map<String, Item> existingMap = new HashMap<>();
        for (Item existing : itemRepository.findByThngNoIn(new ArrayList<>(dedup.keySet()))) {
            existingMap.put(existing.getThngNo(), existing);
        }

        List<Item> toInsert = new ArrayList<>();
        List<String> updatedThngNos = new ArrayList<>();
        for (OnbidItemRaw raw : dedup.values()) {
            String key = raw.getCltrMngNo();
            Item existing = existingMap.get(key);
            if (existing != null) {
                existing.updateFromRaw(raw);
                updatedThngNos.add(key);
            } else {
                toInsert.add(Item.fromRaw(raw));
            }
        }
        if (!toInsert.isEmpty()) {
            itemRepository.saveAll(toInsert);
        }
        if (!updatedThngNos.isEmpty()) {
            Cache cache = cacheManager.getCache("itemDetail");
            if (cache != null) {
                for (String thngNo : updatedThngNos) {
                    cache.evict(thngNo);
                }
            }
            log.debug("upsert: itemDetail 캐시 evict {}건", updatedThngNos.size());
        }
    }

    /**
     * CollectLog 를 독립 트랜잭션으로 저장.
     * 수집 트랜잭션이 롤백되어도 로그는 보존된다.
     * 같은 클래스에서 호출 시 반드시 {@code self.} 로 접근할 것.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveLog(CollectLog clog) {
        collectLogRepository.save(clog);
    }

    /**
     * 입찰결과 페이지 단위 upsert.
     * 자연 키 {@code (thngNo, pbctNo, bidRound)} 로 기존 row 조회 후 update/insert.
     * 결과 상태(낙찰/취소)에 맞춰 {@link Item#status} 도 함께 갱신.
     */
    @Transactional
    public void upsertBidHistoryInTx(List<OnbidBidResultRaw> raws) {
        // 줍줍이 적재한 item 범위(아파트) 안에 있는 cltrMngNo 만 처리.
        // 입찰결과 API 는 우리 필터와 무관하게 prptDivCd 전 범위 부동산을 반환하므로
        // FK(bid_history.thng_no → item.thng_no) 위반을 막기 위해 미리 거른다.
        Set<String> incomingThngNos = new HashSet<>();
        for (OnbidBidResultRaw raw : raws) {
            String key = raw.getCltrMngNo();
            if (key != null && !key.isBlank()) incomingThngNos.add(key);
        }
        if (incomingThngNos.isEmpty()) return;

        Set<String> knownThngNos = new HashSet<>();
        for (Item it : itemRepository.findByThngNoIn(new ArrayList<>(incomingThngNos))) {
            knownThngNos.add(it.getThngNo());
        }

        int skippedOutOfScope = 0;
        for (OnbidBidResultRaw raw : raws) {
            String thngNo = raw.getCltrMngNo();
            if (thngNo == null || thngNo.isBlank()) {
                log.warn("입찰이력 upsert: cltrMngNo 없는 항목 skip");
                continue;
            }
            if (!knownThngNos.contains(thngNo)) {
                skippedOutOfScope++;
                continue;
            }

            BidHistory candidate = BidHistory.fromRaw(raw);
            BidHistory existing = bidHistoryRepository
                    .findByThngNoAndPbctNoAndBidRound(
                            candidate.getThngNo(),
                            candidate.getPbctNo(),
                            candidate.getBidRound())
                    .orElse(null);

            if (existing != null) {
                existing.updateFromRaw(raw);
            } else {
                bidHistoryRepository.save(candidate);
            }

            applyBidResultToItemStatus(thngNo, raw.getPbctStatNm());
        }

        if (skippedOutOfScope > 0) {
            log.debug("입찰이력 upsert: 줍줍 적재 범위 밖 thngNo {}건 skip", skippedOutOfScope);
        }
    }

    /**
     * 입찰결과의 상태({@code pbctStatNm})를 Item 상태에 반영.
     * <ul>
     *   <li>"낙찰" → SOLD</li>
     *   <li>"취소"/"취하" 포함 → CANCELLED</li>
     *   <li>"유찰" → FAILED</li>
     *   <li>그 외는 변경 없음 (목록 수집 결과 유지)</li>
     * </ul>
     */
    private void applyBidResultToItemStatus(String thngNo, String pbctStatNm) {
        if (pbctStatNm == null || pbctStatNm.isBlank()) return;
        com.jupjup.item.domain.ItemStatus next = mapStatus(pbctStatNm);
        if (next == null) return;

        itemRepository.findByThngNo(thngNo).ifPresent(item -> {
            if (item.getStatus() != next) {
                item.changeStatus(next);
                evictItemDetailCache(thngNo);
            }
        });
    }

    private com.jupjup.item.domain.ItemStatus mapStatus(String pbctStatNm) {
        if (pbctStatNm.contains("낙찰")) return com.jupjup.item.domain.ItemStatus.SOLD;
        if (pbctStatNm.contains("취소") || pbctStatNm.contains("취하")) return com.jupjup.item.domain.ItemStatus.CANCELLED;
        if (pbctStatNm.contains("유찰")) return com.jupjup.item.domain.ItemStatus.FAILED;
        return null;
    }

    // ----------------------------------------------------------------
    // Private helpers
    // ----------------------------------------------------------------

    private void evictItemDetailCache(String thngNo) {
        Cache cache = cacheManager.getCache("itemDetail");
        if (cache != null) {
            cache.evict(thngNo);
        }
    }

    private boolean isLastPage(OnbidApiResponse<List<OnbidItemRaw>> response) {
        return isLastPageGeneric(response.getTotalCount(), response.getPageNo(), response.getNumOfRows());
    }

    private boolean isLastPageBid(OnbidApiResponse<List<OnbidBidResultRaw>> response) {
        return isLastPageGeneric(response.getTotalCount(), response.getPageNo(), response.getNumOfRows());
    }

    private boolean isLastPageGeneric(int totalCount, int pageNo, int numOfRows) {
        if (numOfRows <= 0) return true;
        int totalPages = (int) Math.ceil((double) totalCount / numOfRows);
        return pageNo >= totalPages;
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("수집 대기 중 인터럽트 발생");
        }
    }
}
