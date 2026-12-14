package com.medtrack.inventory.dto;

import com.medtrack.inventory.domain.BatchAuditEvent;
import com.medtrack.inventory.domain.MedicineBatch;

import java.util.List;

public record BatchTraceResponse(
        String batchNumber,
        String medicineName,
        List<TracedBatchNode> batches,
        List<BatchAuditEvent> auditTimeline
) {
    public record TracedBatchNode(
            MedicineBatch batch,
            String organizationName,
            String organizationCity
    ) {
    }
}
