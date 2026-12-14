package com.medtrack.transfer.dto;

import java.time.LocalDate;

public record RedistributionRecommendation(
        Long sourceOrganizationId,
        String sourceOrganizationName,
        String sourceCity,
        Long targetOrganizationId,
        String targetOrganizationName,
        String targetCity,
        Long medicineId,
        String medicineName,
        String atcCode,
        Long sourceBatchId,
        String batchNumber,
        LocalDate expiryDate,
        long daysToExpiry,
        int sourceAvailableQty,
        int targetCurrentQty,
        int recommendedTransferQty,
        double distanceKm,
        double urgencyScore,
        String rationale
) {
}
