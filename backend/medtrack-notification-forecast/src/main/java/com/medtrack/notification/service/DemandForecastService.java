package com.medtrack.notification.service;

import com.medtrack.catalog.domain.Medicine;
import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.common.cache.CacheConfig;
import com.medtrack.inventory.domain.BatchStatus;
import com.medtrack.inventory.domain.MedicineBatch;
import com.medtrack.inventory.service.InventoryService;
import com.medtrack.notification.domain.DemandHistoryRecord;
import com.medtrack.notification.dto.DemandForecastResponse;
import com.medtrack.notification.dto.RegionalShortageReport;
import com.medtrack.notification.repository.DemandHistoryRepository;
import com.medtrack.userpharmacy.domain.Organization;
import com.medtrack.userpharmacy.domain.OrganizationType;
import com.medtrack.userpharmacy.service.OrganizationService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DemandForecastService {

    private static final double SMOOTHING_ALPHA = 0.35;

    private final DemandHistoryRepository historyRepository;
    private final InventoryService inventoryService;
    private final OrganizationService organizationService;
    private final MedicineCatalogService catalogService;

    public DemandForecastService(
            DemandHistoryRepository historyRepository,
            InventoryService inventoryService,
            OrganizationService organizationService,
            MedicineCatalogService catalogService) {
        this.historyRepository = historyRepository;
        this.inventoryService = inventoryService;
        this.organizationService = organizationService;
        this.catalogService = catalogService;
    }

    public DemandForecastResponse forecast(Long organizationId, Long medicineId) {
        Medicine med = catalogService.getById(medicineId);
        String orgName = organizationId != null
                ? organizationService.getOrganization(organizationId).getName()
                : "All Network Facilities";

        List<DemandHistoryRecord> rawHistory = organizationId != null
                ? historyRepository.findByOrganizationIdAndMedicineIdOrderByRecordDateAsc(organizationId, medicineId)
                : historyRepository.findByMedicineIdOrderByRecordDateAsc(medicineId);

        Map<LocalDate, Integer> dailyTotals = new TreeMap<>();
        for (DemandHistoryRecord rec : rawHistory) {
            dailyTotals.merge(rec.getRecordDate(), rec.getUnitsDispensed(), Integer::sum);
        }

        List<DemandForecastResponse.DailyPoint> historicalSeries = dailyTotals.entrySet().stream()
                .map(e -> new DemandForecastResponse.DailyPoint(e.getKey(), e.getValue()))
                .toList();

        double smoothedDaily = computeExponentialSmoothing(historicalSeries);
        double slope = computeRecentTrendSlope(historicalSeries);

        LocalDate today = LocalDate.now();
        int currentStock = inventoryService.listBatches(organizationId, medicineId, null).stream()
                .filter(b -> b.getStatus() != BatchStatus.EXPIRED && b.getStatus() != BatchStatus.QUARANTINED)
                .filter(b -> !b.getExpiryDate().isBefore(today))
                .mapToInt(MedicineBatch::getQuantityAvailable)
                .sum();

        List<DemandForecastResponse.DailyPoint> forecastSeries = new ArrayList<>();
        double sum7 = 0;
        double sum14 = 0;
        double sum30 = 0;
        for (int day = 1; day <= 30; day++) {
            double predicted = Math.max(0.5, smoothedDaily + slope * Math.min(day, 14) * 0.5);
            if (day <= 14) {
                forecastSeries.add(new DemandForecastResponse.DailyPoint(today.plusDays(day),
                        Math.round(predicted * 10.0) / 10.0));
                sum14 += predicted;
            }
            if (day <= 7) {
                sum7 += predicted;
            }
            sum30 += predicted;
        }

        double effectiveDaily = Math.max(0.5, smoothedDaily);
        double daysOfSupply = Math.round((currentStock / effectiveDaily) * 10.0) / 10.0;
        LocalDate stockoutDate = today.plusDays((long) Math.floor(daysOfSupply));
        int recommendedReorder = Math.max(0, (int) Math.ceil(sum30 - currentStock + (effectiveDaily * 5)));

        String riskLevel;
        if (currentStock == 0 || daysOfSupply < 4.0) {
            riskLevel = "CRITICAL";
        } else if (daysOfSupply < 10.0) {
            riskLevel = "HIGH";
        } else if (daysOfSupply < 18.0) {
            riskLevel = "MODERATE";
        } else {
            riskLevel = "LOW";
        }

        return new DemandForecastResponse(
                organizationId,
                orgName,
                medicineId,
                med.getGenericName() + " " + med.getStrength(),
                med.getAtcCode(),
                currentStock,
                Math.round(effectiveDaily * 10.0) / 10.0,
                Math.round(slope * 100.0) / 100.0,
                (int) Math.round(sum7),
                (int) Math.round(sum14),
                (int) Math.round(sum30),
                daysOfSupply,
                stockoutDate,
                recommendedReorder,
                riskLevel,
                historicalSeries,
                forecastSeries
        );
    }

    @Cacheable(CacheConfig.SHORTAGE_CACHE)
    public List<RegionalShortageReport> detectRegionalShortages() {
        List<Organization> facilities = organizationService.listOrganizations(null, null).stream()
                .filter(o -> o.getType() != OrganizationType.DISTRIBUTOR)
                .toList();
        List<Medicine> medicines = catalogService.search(null);
        List<MedicineBatch> batches = inventoryService.listBatches(null, null, null);
        List<DemandHistoryRecord> history = historyRepository.findAll();

        LocalDate today = LocalDate.now();
        Map<Long, Map<Long, Integer>> orgMedStock = new HashMap<>();
        for (MedicineBatch b : batches) {
            if (b.getStatus() != BatchStatus.EXPIRED && b.getStatus() != BatchStatus.QUARANTINED
                    && !b.getExpiryDate().isBefore(today)) {
                orgMedStock.computeIfAbsent(b.getOrganizationId(), k -> new HashMap<>())
                        .merge(b.getMedicineId(), b.getQuantityAvailable(), Integer::sum);
            }
        }

        Map<Long, Map<Long, List<Integer>>> orgMedHistory = new HashMap<>();
        for (DemandHistoryRecord r : history) {
            orgMedHistory.computeIfAbsent(r.getOrganizationId(), k -> new HashMap<>())
                    .computeIfAbsent(r.getMedicineId(), k -> new ArrayList<>())
                    .add(r.getUnitsDispensed());
        }

        Map<String, List<Organization>> byCity = facilities.stream()
                .collect(Collectors.groupingBy(Organization::getCity));

        List<RegionalShortageReport> reports = new ArrayList<>();
        for (Map.Entry<String, List<Organization>> entry : byCity.entrySet()) {
            String city = entry.getKey();
            List<Organization> cityOrgs = entry.getValue();

            for (Medicine med : medicines) {
                int lowOrOut = 0;
                int totalCityStock = 0;
                double totalDailyDemand = 0.0;

                for (Organization org : cityOrgs) {
                    int stock = orgMedStock.getOrDefault(org.getId(), Map.of())
                            .getOrDefault(med.getId(), 0);
                    totalCityStock += stock;
                    if (stock <= 25) {
                        lowOrOut++;
                    }
                    List<Integer> hist = orgMedHistory.getOrDefault(org.getId(), Map.of())
                            .getOrDefault(med.getId(), List.of());
                    double avg = hist.isEmpty()
                            ? 4.0
                            : hist.stream().mapToInt(Integer::intValue).average().orElse(4.0);
                    totalDailyDemand += avg;
                }

                double daysSupply = totalDailyDemand > 0
                        ? Math.round((totalCityStock / totalDailyDemand) * 10.0) / 10.0
                        : 99.0;
                double lowRatio = cityOrgs.isEmpty() ? 0.0 : (double) lowOrOut / cityOrgs.size();

                String severity;
                String rec;
                if (daysSupply < 4.5 || lowRatio >= 0.75) {
                    severity = "CRITICAL_SHORTAGE";
                    rec = "Trigger emergency distributor replenishment and cross-city redistribution.";
                } else if (daysSupply < 9.0 || lowRatio >= 0.5) {
                    severity = "SHORTAGE_ALERT";
                    rec = "Prioritize inter-pharmacy stock transfers from surplus zones.";
                } else if (daysSupply < 14.0) {
                    severity = "WATCH";
                    rec = "Monitor daily dispensing velocity; schedule routine reorder.";
                } else {
                    severity = "NORMAL";
                    rec = "Regional buffer adequate.";
                }

                reports.add(new RegionalShortageReport(
                        city,
                        med.getId(),
                        med.getGenericName() + " " + med.getStrength(),
                        med.getAtcCode(),
                        cityOrgs.size(),
                        lowOrOut,
                        totalCityStock,
                        Math.round(totalDailyDemand * 10.0) / 10.0,
                        daysSupply,
                        severity,
                        rec
                ));
            }
        }

        reports.sort(Comparator.comparingDouble(RegionalShortageReport::regionalDaysOfSupply));
        return reports;
    }

    private double computeExponentialSmoothing(List<DemandForecastResponse.DailyPoint> series) {
        if (series.isEmpty()) {
            return 8.0;
        }
        double s = series.get(0).units();
        for (int i = 1; i < series.size(); i++) {
            s = SMOOTHING_ALPHA * series.get(i).units() + (1.0 - SMOOTHING_ALPHA) * s;
        }
        return s;
    }

    private double computeRecentTrendSlope(List<DemandForecastResponse.DailyPoint> series) {
        if (series.size() < 6) {
            return 0.0;
        }
        int n = Math.min(14, series.size());
        int start = series.size() - n;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            double y = series.get(start + i).units();
            sumX += i;
            sumY += y;
            sumXY += i * y;
            sumX2 += i * i;
        }
        double denom = n * sumX2 - sumX * sumX;
        if (denom == 0) {
            return 0.0;
        }
        double slope = (n * sumXY - sumX * sumY) / denom;
        return Math.max(-2.0, Math.min(2.0, slope));
    }
}
