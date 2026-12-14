package com.medtrack.controller;

import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.inventory.domain.BatchStatus;
import com.medtrack.inventory.domain.MedicineBatch;
import com.medtrack.inventory.service.InventoryService;
import com.medtrack.notification.dto.RegionalShortageReport;
import com.medtrack.notification.service.DemandForecastService;
import com.medtrack.notification.service.NotificationService;
import com.medtrack.transfer.domain.TransferStatus;
import com.medtrack.transfer.service.StockTransferService;
import com.medtrack.userpharmacy.service.OrganizationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final OrganizationService organizationService;
    private final MedicineCatalogService catalogService;
    private final InventoryService inventoryService;
    private final StockTransferService transferService;
    private final NotificationService notificationService;
    private final DemandForecastService forecastService;

    public DashboardController(
            OrganizationService organizationService,
            MedicineCatalogService catalogService,
            InventoryService inventoryService,
            StockTransferService transferService,
            NotificationService notificationService,
            DemandForecastService forecastService) {
        this.organizationService = organizationService;
        this.catalogService = catalogService;
        this.inventoryService = inventoryService;
        this.transferService = transferService;
        this.notificationService = notificationService;
        this.forecastService = forecastService;
    }

    @GetMapping("/summary")
    public DashboardSummary summary() {
        List<MedicineBatch> batches = inventoryService.listBatches(null, null, null);
        long totalUnits = batches.stream()
                .filter(b -> b.getStatus() != BatchStatus.EXPIRED && b.getStatus() != BatchStatus.QUARANTINED)
                .mapToLong(MedicineBatch::getQuantityAvailable)
                .sum();
        long expiringSoonUnits = batches.stream()
                .filter(b -> b.getStatus() == BatchStatus.EXPIRING_SOON)
                .mapToLong(MedicineBatch::getQuantityAvailable)
                .sum();
        long pendingTransfers = transferService.listTransfers(null).stream()
                .filter(t -> t.getStatus() == TransferStatus.REQUESTED
                        || t.getStatus() == TransferStatus.APPROVED
                        || t.getStatus() == TransferStatus.IN_TRANSIT)
                .count();
        long unackedAlerts = notificationService.listAlerts(true).size();
        List<RegionalShortageReport> shortages = forecastService.detectRegionalShortages();
        long criticalRegions = shortages.stream()
                .filter(r -> "CRITICAL_SHORTAGE".equals(r.severity()) || "SHORTAGE_ALERT".equals(r.severity()))
                .count();

        return new DashboardSummary(
                organizationService.listOrganizations(null, null).size(),
                catalogService.search(null).size(),
                batches.size(),
                totalUnits,
                expiringSoonUnits,
                pendingTransfers,
                unackedAlerts,
                criticalRegions,
                "MedTrack is a supply chain coordination platform only, not a prescription validation or drug authentication authority."
        );
    }

    public record DashboardSummary(
            int totalOrganizations,
            int totalMedicines,
            int totalBatches,
            long totalAvailableUnits,
            long expiringSoonUnits,
            long activeTransfers,
            long unacknowledgedAlerts,
            long regionalShortageCount,
            String platformScopeNotice
    ) {
    }
}
