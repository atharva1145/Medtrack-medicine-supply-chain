package com.medtrack.transfer.dto;

import com.medtrack.transfer.domain.TransferPriority;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateTransferRequest(
        @NotNull Long sourceOrganizationId,
        @NotNull Long targetOrganizationId,
        @NotNull Long medicineId,
        Long sourceBatchId,
        @Min(1) int quantity,
        TransferPriority priority,
        String reason,
        String requestedBy
) {
}
