package com.medtrack.inventory.repository;

import com.medtrack.inventory.domain.BatchAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BatchAuditEventRepository extends JpaRepository<BatchAuditEvent, Long> {
    List<BatchAuditEvent> findByBatchIdOrderByOccurredAtAsc(Long batchId);
    List<BatchAuditEvent> findByBatchNumberIgnoreCaseOrderByOccurredAtAsc(String batchNumber);
    List<BatchAuditEvent> findTop50ByOrganizationIdOrderByOccurredAtDesc(Long organizationId);
}
