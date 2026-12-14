package com.medtrack.common.events;

import java.time.Instant;

public record TransferStatusChangedEvent(
        Long transferId,
        Long sourceOrganizationId,
        Long targetOrganizationId,
        Long medicineId,
        String batchNumber,
        int quantity,
        String status,
        String priority,
        Instant occurredAt
) {
}
