package com.medtrack.inventory.dto;

import java.time.LocalDate;
import java.util.List;

public record FefoDispenseResponse(
        Long organizationId,
        Long medicineId,
        int requestedQuantity,
        int totalDispensed,
        List<BatchAllocation> allocations
) {
    public record BatchAllocation(
            Long batchId,
            String batchNumber,
            LocalDate expiryDate,
            int quantityDispensed,
            int remainingInBatch
    ) {
    }
}
