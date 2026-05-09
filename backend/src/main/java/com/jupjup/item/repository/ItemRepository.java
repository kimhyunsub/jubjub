package com.jupjup.item.repository;

import com.jupjup.item.domain.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * Item 기본 JPA 레포지토리.
 * 동적 쿼리는 ItemQueryRepository 에서 처리한다.
 */
public interface ItemRepository extends JpaRepository<Item, Long> {

    /** 물건번호로 단건 조회 (upsert 에서 사용) */
    Optional<Item> findByThngNo(String thngNo);

    /** 물건번호 배치 조회 — upsert N+1 방지용 */
    List<Item> findByThngNoIn(List<String> thngNos);

    /**
     * 상세 미수집 물건 목록 조회.
     * 스케줄러가 상세 API 호출 대상을 선정할 때 사용.
     *
     * <p>대상: 입찰 마감 전(bidEndDt > now) ACTIVE/FAILED 미수집 물건.
     * 정렬: 마감 임박 순(bidEndDt ASC) — 사용자에게 곧 노출될 물건부터 채워
     * 할당량 효율을 높인다. 이미 마감된 물건은 노출되지 않으므로 수집 대상에서 제외.</p>
     */
    @Query("""
            SELECT i FROM Item i
            WHERE i.detailCollected = false
              AND i.status IN (com.jupjup.item.domain.ItemStatus.ACTIVE, com.jupjup.item.domain.ItemStatus.FAILED)
              AND i.bidEndDt > CURRENT_TIMESTAMP
            ORDER BY i.bidEndDt ASC
            """)
    List<Item> findPendingDetailItems();

    /**
     * 입찰 마감이 지난 ACTIVE 물건을 EXPIRED 로 일괄 전이한다.
     * 새벽 배치(ItemCollectScheduler)에서 호출한다.
     *
     * @return 전이된 행 수
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Item i
               SET i.status = com.jupjup.item.domain.ItemStatus.EXPIRED
             WHERE i.status = com.jupjup.item.domain.ItemStatus.ACTIVE
               AND i.bidEndDt < CURRENT_TIMESTAMP
            """)
    int expireOverdueActiveItems();
}
