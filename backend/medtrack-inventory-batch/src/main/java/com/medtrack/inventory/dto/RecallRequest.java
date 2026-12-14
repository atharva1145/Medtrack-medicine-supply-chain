package com.medtrack.inventory.dto;

import jakarta.validation.constraints.NotBlank;

public record RecallRequest(
        @NotBlank String reason,
        String actor
) {
}
