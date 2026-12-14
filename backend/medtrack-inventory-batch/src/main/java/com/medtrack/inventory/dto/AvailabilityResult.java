package com.medtrack.inventory.dto;

import java.io.Serializable;
import java.time.LocalDate;

public record AvailabilityResult(
        Long organizationId,
        String organizationName,
        String organizationType,
        String address,
        String city,
        double latitude,
        double longitude,
        String operatingHours,
        String phone,
        double distanceKm,
        Long medicineId,
        String genericName,
        String brandName,
        String atcCode,
        String dosageForm,
        String strength,
        String cdscoSchedule,
        int totalAvailable,
        LocalDate earliestExpiry,
        long daysToEarliestExpiry,
        double unitPriceInr,
        String stockStatus,
        int batchCount
) implements Serializable {
}
