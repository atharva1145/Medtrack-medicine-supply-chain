package com.medtrack.userpharmacy.dto;

import com.medtrack.userpharmacy.domain.OrganizationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateOrganizationRequest(
        @NotBlank String name,
        @NotBlank String registrationNumber,
        @NotNull OrganizationType type,
        @NotBlank String address,
        @NotBlank String city,
        @NotBlank String state,
        String postalCode,
        Double latitude,
        Double longitude,
        String phone,
        String email,
        String operatingHours
) {
}
