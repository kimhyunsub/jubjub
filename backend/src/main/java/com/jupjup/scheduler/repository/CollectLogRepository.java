package com.jupjup.scheduler.repository;

import com.jupjup.scheduler.domain.CollectLog;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 수집 이력 JPA 레포지토리.
 */
public interface CollectLogRepository extends JpaRepository<CollectLog, Long> {
}
