package com.medtrack.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record DispenseRequest(
        @Min(1) int quantity,
        @NotBlank String actor,
        String notes
) {
}
