package com.medtrack.notification.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

public record DemandForecastResponse(
        Long organizationId,
        String organizationName,
        Long medicineId,
        String medicineName,
        String atcCode,
        int currentStock,
        double avgDailyDemand,
        double trendSlopePerDay,
        int forecast7Day,
        int forecast14Day,
        int forecast30Day,
        double daysOfSupplyRemaining,
        LocalDate predictedStockoutDate,
        int recommendedReorderQty,
        String riskLevel,
        List<DailyPoint> historicalSeries,
        List<DailyPoint> forecastSeries
) implements Serializable {
    public record DailyPoint(LocalDate date, double units) implements Serializable {
    }
}
