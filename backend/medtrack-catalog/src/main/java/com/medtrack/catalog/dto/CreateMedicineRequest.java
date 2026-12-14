package com.medtrack.catalog.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateMedicineRequest(
        @NotBlank String genericName,
        @NotBlank String brandName,
        @NotBlank String atcCode,
        String atcClass,
        @NotBlank String dosageForm,
        @NotBlank String strength,
        String manufacturer,
        String cdscoCode,
        String cdscoSchedule,
        boolean essentialMedicine,
        String ndcCode,
        String storageCondition
) {
}
