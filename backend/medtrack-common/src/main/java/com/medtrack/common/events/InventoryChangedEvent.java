package com.medtrack.common.events;

import java.time.Instant;
import java.time.LocalDate;

public record InventoryChangedEvent(
        Long batchId,
        String batchNumber,
        Long organizationId,
        Long medicineId,
        String changeType,
        int quantityAvailable,
        int reorderThreshold,
        LocalDate expiryDate,
        Instant occurredAt
) {
}
