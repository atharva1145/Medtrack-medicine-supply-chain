package com.medtrack.transfer.service;

import com.medtrack.catalog.domain.Medicine;
import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.common.events.DomainEventPublisher;
import com.medtrack.common.events.TransferStatusChangedEvent;
import com.medtrack.common.exception.BusinessRuleException;
import com.medtrack.common.exception.ResourceNotFoundException;
import com.medtrack.common.geo.GeoUtils;
import com.medtrack.common.security.SecurityContextHelper;
import com.medtrack.inventory.domain.BatchStatus;
import com.medtrack.inventory.domain.MedicineBatch;
import com.medtrack.inventory.service.InventoryService;
import com.medtrack.transfer.domain.StockTransferRequest;
import com.medtrack.transfer.domain.TransferPriority;
import com.medtrack.transfer.domain.TransferStatus;
import com.medtrack.transfer.dto.CreateTransferRequest;
import com.medtrack.transfer.dto.RedistributionRecommendation;
import com.medtrack.transfer.repository.StockTransferRepository;
import com.medtrack.userpharmacy.domain.Organization;
import com.medtrack.userpharmacy.domain.OrganizationType;
import com.medtrack.userpharmacy.service.OrganizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StockTransferService {

    private final StockTransferRepository transferRepository;
    private final InventoryService inventoryService;
    private final OrganizationService organizationService;
    private final MedicineCatalogService catalogService;
    private final DomainEventPublisher eventPublisher;

    public StockTransferService(
            StockTransferRepository transferRepository,
            InventoryService inventoryService,
            OrganizationService organizationService,
            MedicineCatalogService catalogService,
            DomainEventPublisher eventPublisher) {
        this.transferRepository = transferRepository;
        this.inventoryService = inventoryService;
        this.organizationService = organizationService;
        this.catalogService = catalogService;
        this.eventPublisher = eventPublisher;
    }

    public List<StockTransferRequest> listTransfers(TransferStatus status) {
        if (status != null) {
            return transferRepository.findByStatusOrderByCreatedAtDesc(status);
        }
        return transferRepository.findAllByOrderByCreatedAtDesc();
    }

    public StockTransferRequest getTransfer(Long id) {
        return transferRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer request not found: " + id));
    }

    @Transactional
    public StockTransferRequest createRequest(CreateTransferRequest req) {
        if (req.sourceOrganizationId().equals(req.targetOrganizationId())) {
            throw new BusinessRuleException("Source and target organizations must differ");
        }
        organizationService.getOrganization(req.sourceOrganizationId());
        organizationService.getOrganization(req.targetOrganizationId());
        catalogService.getById(req.medicineId());

        MedicineBatch batch = resolveSourceBatch(req);
        if (!batch.getOrganizationId().equals(req.sourceOrganizationId())) {
            throw new BusinessRuleException("Batch does not belong to source organization");
        }
        if (batch.getQuantityAvailable() < req.quantity()) {
            throw new BusinessRuleException("Insufficient available stock on batch " + batch.getBatchNumber()
                    + " (available: " + batch.getQuantityAvailable() + ")");
        }

        StockTransferRequest transfer = new StockTransferRequest();
        transfer.setSourceOrganizationId(req.sourceOrganizationId());
        transfer.setTargetOrganizationId(req.targetOrganizationId());
        transfer.setMedicineId(req.medicineId());
        transfer.setSourceBatchId(batch.getId());
        transfer.setBatchNumber(batch.getBatchNumber());
        transfer.setQuantityRequested(req.quantity());
        transfer.setPriority(req.priority() != null ? req.priority() : TransferPriority.ROUTINE);
        transfer.setStatus(TransferStatus.REQUESTED);
        transfer.setReason(req.reason() != null ? req.reason() : "Inter-facility stock rebalancing");
        transfer.setRequestedBy(req.requestedBy() != null ? req.requestedBy() : "FACILITY_COORDINATOR");

        StockTransferRequest saved = transferRepository.save(transfer);
        publishEvent(saved);
        return saved;
    }

    @Transactional
    public StockTransferRequest approve(Long id, String approver) {
        StockTransferRequest transfer = getTransfer(id);
        SecurityContextHelper.assertOrganizationAccess(transfer.getSourceOrganizationId());
        if (transfer.getStatus() != TransferStatus.REQUESTED) {
            throw new BusinessRuleException("Only REQUESTED transfers can be approved");
        }
        String actor = approver != null && !approver.isBlank() ? approver : "SOURCE_PHARMACY_ADMIN";
        inventoryService.reserveForTransfer(
                transfer.getSourceBatchId(),
                transfer.getQuantityRequested(),
                actor,
                "TRF-" + transfer.getId());

        transfer.setQuantityApproved(transfer.getQuantityRequested());
        transfer.setApprovedBy(actor);
        transfer.setStatus(TransferStatus.APPROVED);
        transfer.setUpdatedAt(Instant.now());
        StockTransferRequest saved = transferRepository.save(transfer);
        publishEvent(saved);
        return saved;
    }

    @Transactional
    public StockTransferRequest dispatch(Long id) {
        StockTransferRequest transfer = getTransfer(id);
        SecurityContextHelper.assertOrganizationAccess(transfer.getSourceOrganizationId());
        if (transfer.getStatus() != TransferStatus.APPROVED) {
            throw new BusinessRuleException("Only APPROVED transfers can be dispatched");
        }
        transfer.setStatus(TransferStatus.IN_TRANSIT);
        transfer.setUpdatedAt(Instant.now());
        StockTransferRequest saved = transferRepository.save(transfer);
        publishEvent(saved);
        return saved;
    }

    @Transactional
    public StockTransferRequest complete(Long id, String receiverActor) {
        StockTransferRequest transfer = getTransfer(id);
        SecurityContextHelper.assertOrganizationAccess(transfer.getTargetOrganizationId());
        if (transfer.getStatus() != TransferStatus.APPROVED && transfer.getStatus() != TransferStatus.IN_TRANSIT) {
            throw new BusinessRuleException("Transfer must be APPROVED or IN_TRANSIT before completion");
        }
        int qty = transfer.getQuantityApproved() != null ? transfer.getQuantityApproved() : transfer.getQuantityRequested();
        String actor = receiverActor != null && !receiverActor.isBlank() ? receiverActor : "TARGET_RECEIVING_DESK";

        MedicineBatch childBatch = inventoryService.completeTransferOutAndCreateTargetBatch(
                transfer.getSourceBatchId(),
                transfer.getTargetOrganizationId(),
                qty,
                actor,
                "TRF-" + transfer.getId());

        transfer.setResultingBatchId(childBatch.getId());
        transfer.setStatus(TransferStatus.COMPLETED);
        transfer.setCompletedAt(Instant.now());
        transfer.setUpdatedAt(Instant.now());
        StockTransferRequest saved = transferRepository.save(transfer);
        publishEvent(saved);
        return saved;
    }

    @Transactional
    public StockTransferRequest rejectOrCancel(Long id, boolean reject, String reason) {
        StockTransferRequest transfer = getTransfer(id);
        if (transfer.getStatus() == TransferStatus.COMPLETED || transfer.getStatus() == TransferStatus.IN_TRANSIT) {
            throw new BusinessRuleException("Cannot cancel or reject a transfer in status " + transfer.getStatus());
        }
        if (transfer.getStatus() == TransferStatus.APPROVED) {
            int qty = transfer.getQuantityApproved() != null ? transfer.getQuantityApproved() : transfer.getQuantityRequested();
            inventoryService.releaseReservation(
                    transfer.getSourceBatchId(), qty, "TRANSFER_CANCELLATION", "TRF-" + transfer.getId());
        }
        transfer.setStatus(reject ? TransferStatus.REJECTED : TransferStatus.CANCELLED);
        if (reason != null && !reason.isBlank()) {
            transfer.setReason(reason);
        }
        transfer.setUpdatedAt(Instant.now());
        StockTransferRequest saved = transferRepository.save(transfer);
        publishEvent(saved);
        return saved;
    }

    public List<RedistributionRecommendation> computeRedistributionRecommendations() {
        List<Organization> orgs = organizationService.listOrganizations(null, null);
        Map<Long, Organization> orgMap = orgs.stream().collect(Collectors.toMap(Organization::getId, o -> o));
        Map<Long, Medicine> medMap = catalogService.search(null).stream()
                .collect(Collectors.toMap(Medicine::getId, m -> m));
        List<MedicineBatch> allBatches = inventoryService.listBatches(null, null, null);
        LocalDate today = LocalDate.now();

        Map<Long, Map<Long, Integer>> orgMedTotals = new HashMap<>();
        for (Organization org : orgs) {
            orgMedTotals.put(org.getId(), new HashMap<>());
        }
        for (MedicineBatch b : allBatches) {
            if (b.getStatus() != BatchStatus.EXPIRED && b.getStatus() != BatchStatus.QUARANTINED
                    && !b.getExpiryDate().isBefore(today)) {
                orgMedTotals.computeIfAbsent(b.getOrganizationId(), k -> new HashMap<>())
                        .merge(b.getMedicineId(), b.getQuantityAvailable(), Integer::sum);
            }
        }

        List<MedicineBatch> expiringSurplusBatches = allBatches.stream()
                .filter(b -> b.getQuantityAvailable() > 30)
                .filter(b -> b.getStatus() != BatchStatus.EXPIRED && b.getStatus() != BatchStatus.QUARANTINED)
                .filter(b -> !b.getExpiryDate().isBefore(today))
                .filter(b -> ChronoUnit.DAYS.between(today, b.getExpiryDate()) <= 90)
                .toList();

        List<RedistributionRecommendation> recommendations = new ArrayList<>();
        for (MedicineBatch sourceBatch : expiringSurplusBatches) {
            Organization sourceOrg = orgMap.get(sourceBatch.getOrganizationId());
            Medicine med = medMap.get(sourceBatch.getMedicineId());
            if (sourceOrg == null || med == null) {
                continue;
            }
            long daysToExpiry = ChronoUnit.DAYS.between(today, sourceBatch.getExpiryDate());
            int transferableQty = Math.max(10, sourceBatch.getQuantityAvailable() - sourceBatch.getReorderThreshold());
            if (transferableQty <= 0) {
                continue;
            }

            for (Organization targetOrg : orgs) {
                if (targetOrg.getId().equals(sourceOrg.getId()) || targetOrg.getType() == OrganizationType.DISTRIBUTOR) {
                    continue;
                }
                int targetStock = orgMedTotals.getOrDefault(targetOrg.getId(), Map.of())
                        .getOrDefault(med.getId(), 0);
                if (targetStock > 30) {
                    continue;
                }

                double distanceKm = GeoUtils.haversineKm(
                        sourceOrg.getLatitude(), sourceOrg.getLongitude(),
                        targetOrg.getLatitude(), targetOrg.getLongitude());
                if (distanceKm > 80.0) {
                    continue;
                }

                int recommendedQty = Math.min(transferableQty, Math.max(20, 60 - targetStock));
                double expiryFactor = Math.max(1.0, (95.0 - daysToExpiry) / 90.0 * 60.0);
                double shortageFactor = targetStock == 0 ? 35.0 : Math.max(5.0, (35.0 - targetStock));
                double distancePenalty = Math.min(20.0, distanceKm * 0.4);
                double urgencyScore = Math.round((expiryFactor + shortageFactor - distancePenalty) * 10.0) / 10.0;

                String rationale = String.format(
                        "Batch %s expires in %d days (%d surplus units) while %s holds only %d units (%.1f km away).",
                        sourceBatch.getBatchNumber(), daysToExpiry, sourceBatch.getQuantityAvailable(),
                        targetOrg.getName(), targetStock, distanceKm);

                recommendations.add(new RedistributionRecommendation(
                        sourceOrg.getId(),
                        sourceOrg.getName(),
                        sourceOrg.getCity(),
                        targetOrg.getId(),
                        targetOrg.getName(),
                        targetOrg.getCity(),
                        med.getId(),
                        med.getGenericName() + " " + med.getStrength(),
                        med.getAtcCode(),
                        sourceBatch.getId(),
                        sourceBatch.getBatchNumber(),
                        sourceBatch.getExpiryDate(),
                        daysToExpiry,
                        sourceBatch.getQuantityAvailable(),
                        targetStock,
                        recommendedQty,
                        distanceKm,
                        urgencyScore,
                        rationale
                ));
            }
        }

        recommendations.sort(Comparator.comparingDouble(RedistributionRecommendation::urgencyScore).reversed());
        return recommendations.stream().limit(15).toList();
    }

    private MedicineBatch resolveSourceBatch(CreateTransferRequest req) {
        if (req.sourceBatchId() != null) {
            return inventoryService.getBatch(req.sourceBatchId());
        }
        return inventoryService.listBatches(req.sourceOrganizationId(), req.medicineId(), null).stream()
                .filter(b -> b.getQuantityAvailable() >= req.quantity())
                .filter(b -> b.getStatus() != BatchStatus.EXPIRED && b.getStatus() != BatchStatus.QUARANTINED)
                .min(Comparator.comparing(MedicineBatch::getExpiryDate))
                .orElseThrow(() -> new BusinessRuleException(
                        "No active FEFO batch at source organization with at least " + req.quantity() + " units"));
    }

    private void publishEvent(StockTransferRequest t) {
        eventPublisher.publishTransferStatusChanged(new TransferStatusChangedEvent(
                t.getId(),
                t.getSourceOrganizationId(),
                t.getTargetOrganizationId(),
                t.getMedicineId(),
                t.getBatchNumber(),
                t.getQuantityRequested(),
                t.getStatus().name(),
                t.getPriority().name(),
                Instant.now()
        ));
    }
}
