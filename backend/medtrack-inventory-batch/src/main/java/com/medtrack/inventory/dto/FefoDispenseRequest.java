package com.medtrack.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record FefoDispenseRequest(
        @NotNull Long medicineId,
        @Min(1) int quantity,
        @NotBlank String actor,
        String notes
) {
}
