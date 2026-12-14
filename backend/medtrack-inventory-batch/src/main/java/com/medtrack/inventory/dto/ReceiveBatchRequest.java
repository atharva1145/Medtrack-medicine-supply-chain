package com.medtrack.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ReceiveBatchRequest(
        @NotNull Long organizationId,
        @NotNull Long medicineId,
        @NotBlank String batchNumber,
        String lotCode,
        String manufacturer,
        @NotNull LocalDate manufacturedDate,
        @NotNull LocalDate expiryDate,
        @Min(1) int quantity,
        @Min(0) int reorderThreshold,
        double unitPriceInr,
        Long originDistributorId,
        String actor
) {
}
