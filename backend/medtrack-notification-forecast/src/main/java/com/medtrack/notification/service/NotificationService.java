package com.medtrack.notification.service;

import com.medtrack.catalog.domain.Medicine;
import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.common.events.InventoryChangedEvent;
import com.medtrack.common.events.TransferStatusChangedEvent;
import com.medtrack.common.exception.ResourceNotFoundException;
import com.medtrack.inventory.domain.BatchStatus;
import com.medtrack.inventory.domain.MedicineBatch;
import com.medtrack.inventory.service.InventoryService;
import com.medtrack.notification.domain.AlertSeverity;
import com.medtrack.notification.domain.AlertType;
import com.medtrack.notification.domain.StockAlert;
import com.medtrack.notification.dto.RegionalShortageReport;
import com.medtrack.notification.repository.StockAlertRepository;
import com.medtrack.userpharmacy.domain.Organization;
import com.medtrack.userpharmacy.service.OrganizationService;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class NotificationService {

    private final StockAlertRepository alertRepository;
    private final InventoryService inventoryService;
    private final OrganizationService organizationService;
    private final MedicineCatalogService catalogService;
    private final DemandForecastService forecastService;
    private final AlertStreamService alertStreamService;

    public NotificationService(
            StockAlertRepository alertRepository,
            InventoryService inventoryService,
            OrganizationService organizationService,
            MedicineCatalogService catalogService,
            DemandForecastService forecastService,
            AlertStreamService alertStreamService) {
        this.alertRepository = alertRepository;
        this.inventoryService = inventoryService;
        this.organizationService = organizationService;
        this.catalogService = catalogService;
        this.forecastService = forecastService;
        this.alertStreamService = alertStreamService;
    }

    public List<StockAlert> listAlerts(boolean unacknowledgedOnly) {
        return unacknowledgedOnly
                ? alertRepository.findByAcknowledgedFalseOrderByCreatedAtDesc()
                : alertRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public StockAlert acknowledge(Long alertId) {
        StockAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + alertId));
        alert.setAcknowledged(true);
        return alertRepository.save(alert);
    }

    @EventListener
    @Transactional
    public void onInventoryChanged(InventoryChangedEvent event) {
        evaluateBatchEvent(event);
    }

    @EventListener
    @Transactional
    public void onTransferChanged(TransferStatusChangedEvent event) {
        handleTransferEvent(event);
    }

    @Transactional
    public void evaluateBatchEvent(InventoryChangedEvent event) {
        Organization org = organizationService.getOrganization(event.organizationId());
        Medicine med = catalogService.getById(event.medicineId());
        String medLabel = med.getGenericName() + " (" + med.getStrength() + ")";

        if ("RECALLED".equals(event.changeType())) {
            createOrgAlertIfAbsent(event.organizationId(), event.medicineId(), event.batchId(), org.getCity(),
                    AlertType.BATCH_RECALL, AlertSeverity.CRITICAL,
                    "RECALL QUARANTINE: Batch " + event.batchNumber() + " of " + medLabel + " at " + org.getName()
                            + " has been quarantined across supply chain lineage.");
            return;
        }

        if (event.quantityAvailable() <= 0) {
            createOrgAlertIfAbsent(event.organizationId(), event.medicineId(), event.batchId(), org.getCity(),
                    AlertType.STOCKOUT, AlertSeverity.CRITICAL,
                    org.getName() + " has stocked out of " + medLabel + " on batch " + event.batchNumber() + ".");
        } else if (event.quantityAvailable() <= event.reorderThreshold()) {
            createOrgAlertIfAbsent(event.organizationId(), event.medicineId(), event.batchId(), org.getCity(),
                    AlertType.LOW_STOCK, AlertSeverity.WARNING,
                    org.getName() + " is below reorder threshold (" + event.quantityAvailable() + "/"
                            + event.reorderThreshold() + " units) for " + medLabel + ".");
        }

        if (event.expiryDate() != null) {
            long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), event.expiryDate());
            if (daysLeft < 0) {
                createOrgAlertIfAbsent(event.organizationId(), event.medicineId(), event.batchId(), org.getCity(),
                        AlertType.EXPIRED, AlertSeverity.CRITICAL,
                        "Batch " + event.batchNumber() + " of " + medLabel + " at " + org.getName() + " has expired.");
            } else if (daysLeft <= 60 && event.quantityAvailable() > 0) {
                createOrgAlertIfAbsent(event.organizationId(), event.medicineId(), event.batchId(), org.getCity(),
                        AlertType.EXPIRING_SOON, AlertSeverity.WARNING,
                        "Batch " + event.batchNumber() + " of " + medLabel + " at " + org.getName()
                                + " expires in " + daysLeft + " days (" + event.quantityAvailable()
                                + " units eligible for redistribution).");
            }
        }
    }

    @Transactional
    public void handleTransferEvent(TransferStatusChangedEvent event) {
        Organization source = organizationService.getOrganization(event.sourceOrganizationId());
        Organization target = organizationService.getOrganization(event.targetOrganizationId());
        Medicine med = catalogService.getById(event.medicineId());

        StockAlert alert = new StockAlert();
        alert.setOrganizationId(event.targetOrganizationId());
        alert.setMedicineId(event.medicineId());
        alert.setRegionCity(target.getCity());
        alert.setAlertType(AlertType.TRANSFER_UPDATE);
        alert.setSeverity("COMPLETED".equals(event.status()) ? AlertSeverity.INFO : AlertSeverity.WARNING);
        alert.setMessage(String.format("Transfer #TRF-%d (%s, %d units of %s) from %s to %s is now %s.",
                event.transferId(), event.batchNumber(), event.quantity(), med.getGenericName(),
                source.getName(), target.getName(), event.status()));
        StockAlert saved = alertRepository.save(alert);
        alertStreamService.broadcast(saved);
    }

    @Scheduled(fixedDelay = 300_000)
    @Transactional
    public int runFullSupplyScan() {
        inventoryService.refreshExpiryStatuses();
        int created = 0;

        for (MedicineBatch b : inventoryService.listBatches(null, null, null)) {
            if (b.getStatus() == BatchStatus.EXPIRED || b.getStatus() == BatchStatus.EXPIRING_SOON
                    || b.getQuantityAvailable() <= b.getReorderThreshold()) {
                int before = (int) alertRepository.count();
                evaluateBatchEvent(new InventoryChangedEvent(
                        b.getId(), b.getBatchNumber(), b.getOrganizationId(), b.getMedicineId(),
                        "SCHEDULED_SCAN", b.getQuantityAvailable(), b.getReorderThreshold(),
                        b.getExpiryDate(), java.time.Instant.now()));
                created += (int) alertRepository.count() - before;
            }
        }

        for (RegionalShortageReport report : forecastService.detectRegionalShortages()) {
            if ("CRITICAL_SHORTAGE".equals(report.severity()) || "SHORTAGE_ALERT".equals(report.severity())) {
                boolean exists = alertRepository.existsByRegionCityAndMedicineIdAndAlertTypeAndAcknowledgedFalse(
                        report.city(), report.medicineId(), AlertType.REGIONAL_SHORTAGE);
                if (!exists) {
                    StockAlert alert = new StockAlert();
                    alert.setMedicineId(report.medicineId());
                    alert.setRegionCity(report.city());
                    alert.setAlertType(AlertType.REGIONAL_SHORTAGE);
                    alert.setSeverity("CRITICAL_SHORTAGE".equals(report.severity())
                            ? AlertSeverity.CRITICAL : AlertSeverity.WARNING);
                    alert.setMessage(String.format("Regional shortage in %s for %s: %.1f days supply across %d/%d low/out facilities.",
                            report.city(), report.medicineName(), report.regionalDaysOfSupply(),
                            report.facilitiesLowOrOut(), report.totalFacilities()));
                    StockAlert saved = alertRepository.save(alert);
                    alertStreamService.broadcast(saved);
                    created++;
                }
            }
        }
        return created;
    }

    private void createOrgAlertIfAbsent(
            Long orgId,
            Long medId,
            Long batchId,
            String city,
            AlertType type,
            AlertSeverity severity,
            String message) {
        if (alertRepository.existsByOrganizationIdAndMedicineIdAndAlertTypeAndAcknowledgedFalse(orgId, medId, type)) {
            return;
        }
        StockAlert alert = new StockAlert();
        alert.setOrganizationId(orgId);
        alert.setMedicineId(medId);
        alert.setBatchId(batchId);
        alert.setRegionCity(city);
        alert.setAlertType(type);
        alert.setSeverity(severity);
        alert.setMessage(message);
        StockAlert saved = alertRepository.save(alert);
        alertStreamService.broadcast(saved);
    }
}
