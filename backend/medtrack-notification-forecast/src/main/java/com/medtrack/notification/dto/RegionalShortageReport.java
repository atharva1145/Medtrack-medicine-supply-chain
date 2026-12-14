package com.medtrack.notification.dto;

import java.io.Serializable;

public record RegionalShortageReport(
        String city,
        Long medicineId,
        String medicineName,
        String atcCode,
        int totalFacilities,
        int facilitiesLowOrOut,
        int totalCityStock,
        double totalDailyDemand,
        double regionalDaysOfSupply,
        String severity,
        String recommendation
) implements Serializable {
}
