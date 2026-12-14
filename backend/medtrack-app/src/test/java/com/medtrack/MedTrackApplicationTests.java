package com.medtrack;

import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.inventory.dto.AvailabilityResult;
import com.medtrack.inventory.dto.BatchTraceResponse;
import com.medtrack.inventory.service.InventoryService;
import com.medtrack.notification.dto.DemandForecastResponse;
import com.medtrack.notification.dto.RegionalShortageReport;
import com.medtrack.notification.service.DemandForecastService;
import com.medtrack.notification.service.NotificationService;
import com.medtrack.transfer.domain.StockTransferRequest;
import com.medtrack.transfer.domain.TransferPriority;
import com.medtrack.transfer.domain.TransferStatus;
import com.medtrack.transfer.dto.CreateTransferRequest;
import com.medtrack.transfer.dto.RedistributionRecommendation;
import com.medtrack.transfer.service.StockTransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MedTrackApplicationTests {

    @Autowired
    private MedicineCatalogService catalogService;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private StockTransferService transferService;

    @Autowired
    private DemandForecastService forecastService;

    @Autowired
    private NotificationService notificationService;

    @Test
    void contextLoadsAndSeedsSyntheticSupplyChain() {
        assertThat(catalogService.search(null)).hasSizeGreaterThanOrEqualTo(10);
        assertThat(notificationService.listAlerts(false)).isNotEmpty();
    }

    @Test
    void locationAvailabilitySearchFindsNearbyPharmacies() {
        List<AvailabilityResult> results = inventoryService.searchAvailability("Metformin", 12.9716, 77.5946, 30.0);
        assertThat(results).isNotEmpty();
        assertThat(results).allMatch(r -> r.distanceKm() <= 30.0);
        assertThat(results.get(0).atcCode()).isEqualTo("A10BA02");
    }

    @Test
    void batchTraceabilityPreservesLineageAcrossTransfers() {
        BatchTraceResponse trace = inventoryService.traceByBatchNumber("MET-26A1");
        assertThat(trace.batches()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(trace.auditTimeline()).isNotEmpty();
        assertThat(trace.batches().stream().anyMatch(n -> n.batch().getParentBatchId() != null)).isTrue();
    }

    @Test
    void expiryAwareRedistributionAndTransferLifecycleWorkEndToEnd() {
        List<RedistributionRecommendation> recommendations = transferService.computeRedistributionRecommendations();
        assertThat(recommendations).isNotEmpty();

        RedistributionRecommendation top = recommendations.get(0);
        StockTransferRequest req = transferService.createRequest(new CreateTransferRequest(
                top.sourceOrganizationId(),
                top.targetOrganizationId(),
                top.medicineId(),
                top.sourceBatchId(),
                10,
                TransferPriority.EXPIRY_REDISTRIBUTION,
                "Automated test redistribution",
                "JUNIT_COORDINATOR"
        ));
        assertThat(req.getStatus()).isEqualTo(TransferStatus.REQUESTED);

        StockTransferRequest approved = transferService.approve(req.getId(), "JUNIT_APPROVER");
        assertThat(approved.getStatus()).isEqualTo(TransferStatus.APPROVED);

        StockTransferRequest completed = transferService.complete(req.getId(), "JUNIT_RECEIVER");
        assertThat(completed.getStatus()).isEqualTo(TransferStatus.COMPLETED);
        assertThat(completed.getResultingBatchId()).isNotNull();
    }

    @Test
    void demandForecastAndRegionalShortageDetectionComputeMetrics() {
        Long insulinId = catalogService.findByAtcCode("A10AE04").get(0).getId();
        DemandForecastResponse forecast = forecastService.forecast(null, insulinId);
        assertThat(forecast.avgDailyDemand()).isGreaterThan(0);
        assertThat(forecast.forecast14Day()).isGreaterThan(0);
        assertThat(forecast.historicalSeries()).hasSize(21);
        assertThat(forecast.forecastSeries()).hasSize(14);

        List<RegionalShortageReport> shortages = forecastService.detectRegionalShortages();
        assertThat(shortages).isNotEmpty();
    }
}
