package com.medtrack.inventory.dto;

import java.util.List;

public record RecallResponse(
        String batchNumber,
        int batchesQuarantined,
        int totalUnitsQuarantined,
        List<Long> quarantinedBatchIds,
        List<Long> affectedOrganizationIds,
        String reason
) {
}
