package com.medtrack.inventory.service;

import com.medtrack.catalog.domain.Medicine;
import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.common.cache.CacheConfig;
import com.medtrack.common.events.DomainEventPublisher;
import com.medtrack.common.events.InventoryChangedEvent;
import com.medtrack.common.exception.BusinessRuleException;
import com.medtrack.common.exception.ResourceNotFoundException;
import com.medtrack.common.geo.GeoUtils;
import com.medtrack.common.security.SecurityContextHelper;
import com.medtrack.inventory.domain.AuditEventType;
import com.medtrack.inventory.domain.BatchAuditEvent;
import com.medtrack.inventory.domain.BatchStatus;
import com.medtrack.inventory.domain.MedicineBatch;
import com.medtrack.inventory.dto.AvailabilityResult;
import com.medtrack.inventory.dto.BatchTraceResponse;
import com.medtrack.inventory.dto.DispenseRequest;
import com.medtrack.inventory.dto.FefoDispenseRequest;
import com.medtrack.inventory.dto.FefoDispenseResponse;
import com.medtrack.inventory.dto.RecallResponse;
import com.medtrack.inventory.dto.ReceiveBatchRequest;
import com.medtrack.inventory.repository.BatchAuditEventRepository;
import com.medtrack.inventory.repository.MedicineBatchRepository;
import com.medtrack.userpharmacy.domain.Organization;
import com.medtrack.userpharmacy.service.OrganizationService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InventoryService {

    private static final int EXPIRING_SOON_DAYS = 60;

    private final MedicineBatchRepository batchRepository;
    private final BatchAuditEventRepository auditRepository;
    private final OrganizationService organizationService;
    private final MedicineCatalogService catalogService;
    private final DomainEventPublisher eventPublisher;

    public InventoryService(
            MedicineBatchRepository batchRepository,
            BatchAuditEventRepository auditRepository,
            OrganizationService organizationService,
            MedicineCatalogService catalogService,
            DomainEventPublisher eventPublisher) {
        this.batchRepository = batchRepository;
        this.auditRepository = auditRepository;
        this.organizationService = organizationService;
        this.catalogService = catalogService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.AVAILABILITY_CACHE, CacheConfig.SHORTAGE_CACHE}, allEntries = true)
    public MedicineBatch receiveBatch(ReceiveBatchRequest request) {
        SecurityContextHelper.assertOrganizationAccess(request.organizationId());
        organizationService.getOrganization(request.organizationId());
        Medicine medicine = catalogService.getById(request.medicineId());

        if (request.expiryDate().isBefore(request.manufacturedDate())) {
            throw new BusinessRuleException("Expiry date cannot precede manufactured date");
        }

        MedicineBatch batch = new MedicineBatch();
        batch.setOrganizationId(request.organizationId());
        batch.setMedicineId(request.medicineId());
        batch.setBatchNumber(request.batchNumber().trim().toUpperCase());
        batch.setLotCode(request.lotCode());
        batch.setManufacturer(request.manufacturer() != null ? request.manufacturer() : medicine.getManufacturer());
        batch.setManufacturedDate(request.manufacturedDate());
        batch.setExpiryDate(request.expiryDate());
        batch.setQuantityInitial(request.quantity());
        batch.setQuantityAvailable(request.quantity());
        batch.setQuantityReserved(0);
        batch.setReorderThreshold(request.reorderThreshold() > 0 ? request.reorderThreshold() : 25);
        batch.setUnitPriceInr(request.unitPriceInr() > 0 ? request.unitPriceInr() : 120.0);
        batch.setOriginDistributorId(request.originDistributorId());
        batch.setStatus(computeStatus(batch));

        MedicineBatch saved = batchRepository.save(batch);
        String actor = request.actor() != null && !request.actor().isBlank() ? request.actor() : "PHARMACY_RECEIVING";
        recordAudit(saved, AuditEventType.RECEIVED, request.quantity(), actor, null,
                "Initial batch receipt (" + saved.getQuantityInitial() + " units)");
        publishInventoryEvent(saved, "RECEIVED");
        return saved;
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.AVAILABILITY_CACHE, CacheConfig.SHORTAGE_CACHE}, allEntries = true)
    public MedicineBatch dispense(Long batchId, DispenseRequest request) {
        MedicineBatch batch = getBatch(batchId);
        SecurityContextHelper.assertOrganizationAccess(batch.getOrganizationId());
        if (batch.getExpiryDate().isBefore(LocalDate.now()) || batch.getStatus() == BatchStatus.EXPIRED) {
            throw new BusinessRuleException("Cannot dispense from expired batch: " + batch.getBatchNumber());
        }
        if (batch.getStatus() == BatchStatus.QUARANTINED) {
            throw new BusinessRuleException("Cannot dispense from quarantined batch: " + batch.getBatchNumber());
        }
        if (batch.getQuantityAvailable() < request.quantity()) {
            throw new BusinessRuleException("Insufficient available quantity in batch " + batch.getBatchNumber()
                    + " (available: " + batch.getQuantityAvailable() + ")");
        }

        batch.setQuantityAvailable(batch.getQuantityAvailable() - request.quantity());
        batch.setStatus(computeStatus(batch));
        batch.setUpdatedAt(Instant.now());

        MedicineBatch saved = batchRepository.save(batch);
        recordAudit(saved, AuditEventType.DISPENSED, -request.quantity(), request.actor(), null,
                request.notes() != null ? request.notes() : "Dispensed to patient");
        publishInventoryEvent(saved, "DISPENSED");
        return saved;
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.AVAILABILITY_CACHE, CacheConfig.SHORTAGE_CACHE}, allEntries = true)
    public FefoDispenseResponse dispenseFefo(Long organizationId, FefoDispenseRequest request) {
        SecurityContextHelper.assertOrganizationAccess(organizationId);
        organizationService.getOrganization(organizationId);
        catalogService.getById(request.medicineId());

        LocalDate today = LocalDate.now();
        List<MedicineBatch> eligible = batchRepository.findByOrganizationIdAndMedicineId(organizationId, request.medicineId())
                .stream()
                .filter(b -> b.getQuantityAvailable() > 0)
                .filter(b -> b.getStatus() != BatchStatus.EXPIRED && b.getStatus() != BatchStatus.QUARANTINED)
                .filter(b -> !b.getExpiryDate().isBefore(today))
                .sorted(Comparator.comparing(MedicineBatch::getExpiryDate))
                .toList();

        int totalAvailable = eligible.stream().mapToInt(MedicineBatch::getQuantityAvailable).sum();
        if (totalAvailable < request.quantity()) {
            throw new BusinessRuleException("Insufficient FEFO stock at organization #" + organizationId
                    + " (requested: " + request.quantity() + ", available: " + totalAvailable + ")");
        }

        int remainingToDispense = request.quantity();
        List<FefoDispenseResponse.BatchAllocation> allocations = new ArrayList<>();
        for (MedicineBatch batch : eligible) {
            if (remainingToDispense == 0) {
                break;
            }
            int take = Math.min(remainingToDispense, batch.getQuantityAvailable());
            batch.setQuantityAvailable(batch.getQuantityAvailable() - take);
            batch.setStatus(computeStatus(batch));
            batch.setUpdatedAt(Instant.now());
            MedicineBatch saved = batchRepository.save(batch);

            recordAudit(saved, AuditEventType.DISPENSED, -take, request.actor(), null,
                    request.notes() != null && !request.notes().isBlank()
                            ? request.notes()
                            : "FEFO auto-dispense (" + take + " units)");
            publishInventoryEvent(saved, "DISPENSED");

            allocations.add(new FefoDispenseResponse.BatchAllocation(
                    saved.getId(), saved.getBatchNumber(), saved.getExpiryDate(), take, saved.getQuantityAvailable()));
            remainingToDispense -= take;
        }

        return new FefoDispenseResponse(
                organizationId, request.medicineId(), request.quantity(), request.quantity(), allocations);
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.AVAILABILITY_CACHE, CacheConfig.SHORTAGE_CACHE}, allEntries = true)
    public RecallResponse recallBatch(String batchNumber, String actor, String reason) {
        String normalized = batchNumber.trim().toUpperCase();
        List<MedicineBatch> initial = batchRepository.findByBatchNumberIgnoreCase(normalized);
        if (initial.isEmpty()) {
            throw new ResourceNotFoundException("No batches found for recall: " + batchNumber);
        }

        // Traverse full split-batch lineage via BFS so all redistributed child batches are quarantined
        Map<Long, MedicineBatch> lineageMap = new LinkedHashMap<>();
        Queue<MedicineBatch> queue = new ArrayDeque<>(initial);
        while (!queue.isEmpty()) {
            MedicineBatch current = queue.poll();
            if (lineageMap.containsKey(current.getId())) {
                continue;
            }
            lineageMap.put(current.getId(), current);
            for (MedicineBatch child : batchRepository.findByParentBatchId(current.getId())) {
                if (!lineageMap.containsKey(child.getId())) {
                    queue.add(child);
                }
            }
        }

        String resolvedActor = actor != null && !actor.isBlank() ? actor : "QUALITY_RECALL_DESK";
        List<Long> quarantinedIds = new ArrayList<>();
        Set<Long> affectedOrgIds = new LinkedHashSet<>();
        int totalUnitsQuarantined = 0;

        for (MedicineBatch batch : lineageMap.values()) {
            affectedOrgIds.add(batch.getOrganizationId());
            if (batch.getStatus() != BatchStatus.QUARANTINED) {
                batch.setStatus(BatchStatus.QUARANTINED);
                batch.setUpdatedAt(Instant.now());
                MedicineBatch saved = batchRepository.save(batch);
                quarantinedIds.add(saved.getId());
                totalUnitsQuarantined += saved.getQuantityAvailable() + saved.getQuantityReserved();
                recordAudit(saved, AuditEventType.QUARANTINED, 0, resolvedActor, "RECALL-" + normalized,
                        "Batch recall quarantine: " + reason);
                publishInventoryEvent(saved, "RECALLED");
            }
        }

        return new RecallResponse(
                normalized,
                quarantinedIds.size(),
                totalUnitsQuarantined,
                quarantinedIds,
                new ArrayList<>(affectedOrgIds),
                reason
        );
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.AVAILABILITY_CACHE, CacheConfig.SHORTAGE_CACHE}, allEntries = true)
    public MedicineBatch reserveForTransfer(Long batchId, int quantity, String actor, String transferRef) {
        MedicineBatch batch = getBatch(batchId);
        if (batch.getStatus() == BatchStatus.QUARANTINED) {
            throw new BusinessRuleException("Cannot transfer quarantined batch: " + batch.getBatchNumber());
        }
        if (batch.getExpiryDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Cannot transfer expired batch: " + batch.getBatchNumber());
        }
        if (batch.getQuantityAvailable() < quantity) {
            throw new BusinessRuleException("Insufficient available stock to reserve in batch " + batch.getBatchNumber());
        }
        batch.setQuantityAvailable(batch.getQuantityAvailable() - quantity);
        batch.setQuantityReserved(batch.getQuantityReserved() + quantity);
        batch.setStatus(computeStatus(batch));
        batch.setUpdatedAt(Instant.now());

        MedicineBatch saved = batchRepository.save(batch);
        recordAudit(saved, AuditEventType.RESERVED, -quantity, actor, transferRef,
                "Reserved " + quantity + " units for transfer " + transferRef);
        publishInventoryEvent(saved, "RESERVED");
        return saved;
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.AVAILABILITY_CACHE, CacheConfig.SHORTAGE_CACHE}, allEntries = true)
    public void releaseReservation(Long batchId, int quantity, String actor, String transferRef) {
        MedicineBatch batch = getBatch(batchId);
        int toRelease = Math.min(quantity, batch.getQuantityReserved());
        batch.setQuantityReserved(batch.getQuantityReserved() - toRelease);
        batch.setQuantityAvailable(batch.getQuantityAvailable() + toRelease);
        batch.setStatus(computeStatus(batch));
        batch.setUpdatedAt(Instant.now());

        MedicineBatch saved = batchRepository.save(batch);
        recordAudit(saved, AuditEventType.RELEASED, toRelease, actor, transferRef,
                "Released reserved units from cancelled/rejected transfer " + transferRef);
        publishInventoryEvent(saved, "RELEASED");
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.AVAILABILITY_CACHE, CacheConfig.SHORTAGE_CACHE}, allEntries = true)
    public MedicineBatch completeTransferOutAndCreateTargetBatch(
            Long sourceBatchId,
            Long targetOrganizationId,
            int quantity,
            String actor,
            String transferRef) {
        MedicineBatch source = getBatch(sourceBatchId);
        if (source.getQuantityReserved() < quantity) {
            throw new BusinessRuleException("Reserved stock mismatch on batch " + source.getBatchNumber());
        }
        source.setQuantityReserved(source.getQuantityReserved() - quantity);
        source.setStatus(computeStatus(source));
        source.setUpdatedAt(Instant.now());
        batchRepository.save(source);

        recordAudit(source, AuditEventType.TRANSFERRED_OUT, 0, actor, transferRef,
                "Dispatched " + quantity + " reserved units to organization #" + targetOrganizationId);
        publishInventoryEvent(source, "TRANSFERRED_OUT");

        MedicineBatch child = new MedicineBatch();
        child.setOrganizationId(targetOrganizationId);
        child.setMedicineId(source.getMedicineId());
        child.setBatchNumber(source.getBatchNumber());
        child.setLotCode(source.getLotCode());
        child.setManufacturer(source.getManufacturer());
        child.setManufacturedDate(source.getManufacturedDate());
        child.setExpiryDate(source.getExpiryDate());
        child.setQuantityInitial(quantity);
        child.setQuantityAvailable(quantity);
        child.setQuantityReserved(0);
        child.setReorderThreshold(source.getReorderThreshold());
        child.setUnitPriceInr(source.getUnitPriceInr());
        child.setOriginDistributorId(source.getOriginDistributorId() != null
                ? source.getOriginDistributorId()
                : source.getOrganizationId());
        child.setParentBatchId(source.getId());
        child.setStatus(computeStatus(child));

        MedicineBatch savedChild = batchRepository.save(child);
        recordAudit(savedChild, AuditEventType.TRANSFERRED_IN, quantity, actor, transferRef,
                "Received via redistribution from organization #" + source.getOrganizationId()
                        + " (parent batch #" + source.getId() + ")");
        publishInventoryEvent(savedChild, "TRANSFERRED_IN");
        return savedChild;
    }

    public MedicineBatch getBatch(Long id) {
        return batchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + id));
    }

    public List<MedicineBatch> listBatches(Long organizationId, Long medicineId, BatchStatus status) {
        List<MedicineBatch> all;
        if (organizationId != null && medicineId != null) {
            all = batchRepository.findByOrganizationIdAndMedicineId(organizationId, medicineId);
        } else if (organizationId != null) {
            all = batchRepository.findByOrganizationId(organizationId);
        } else if (medicineId != null) {
            all = batchRepository.findByMedicineId(medicineId);
        } else {
            all = batchRepository.findAll();
        }
        return all.stream()
                .filter(b -> status == null || b.getStatus() == status)
                .sorted(Comparator.comparing(MedicineBatch::getExpiryDate))
                .toList();
    }

    public List<BatchAuditEvent> getBatchAudit(Long batchId) {
        getBatch(batchId);
        return auditRepository.findByBatchIdOrderByOccurredAtAsc(batchId);
    }

    public List<BatchAuditEvent> getRecentOrganizationAudit(Long organizationId) {
        return auditRepository.findTop50ByOrganizationIdOrderByOccurredAtDesc(organizationId);
    }

    public BatchTraceResponse traceByBatchNumber(String batchNumber) {
        List<MedicineBatch> batches = batchRepository.findByBatchNumberIgnoreCase(batchNumber.trim());
        if (batches.isEmpty()) {
            throw new ResourceNotFoundException("No batches found for batch number: " + batchNumber);
        }
        Medicine medicine = catalogService.getById(batches.get(0).getMedicineId());
        List<BatchTraceResponse.TracedBatchNode> nodes = batches.stream()
                .map(b -> {
                    Organization org = organizationService.getOrganization(b.getOrganizationId());
                    return new BatchTraceResponse.TracedBatchNode(b, org.getName(), org.getCity());
                })
                .toList();
        List<BatchAuditEvent> timeline = auditRepository.findByBatchNumberIgnoreCaseOrderByOccurredAtAsc(batchNumber.trim());
        return new BatchTraceResponse(batchNumber.toUpperCase(),
                medicine.getGenericName() + " (" + medicine.getBrandName() + ")", nodes, timeline);
    }

    @Cacheable(value = CacheConfig.AVAILABILITY_CACHE,
            key = "(#query == null ? '' : #query.trim().toLowerCase()) + ':' + #lat + ':' + #lng + ':' + #radiusKm")
    public List<AvailabilityResult> searchAvailability(String query, double lat, double lng, double radiusKm) {
        List<Medicine> matchedMedicines = catalogService.search(query);
        if (matchedMedicines.isEmpty()) {
            return List.of();
        }
        Map<Long, Medicine> medicineMap = matchedMedicines.stream()
                .collect(Collectors.toMap(Medicine::getId, m -> m));
        Map<Long, Organization> orgMap = organizationService.listOrganizations(null, null).stream()
                .collect(Collectors.toMap(Organization::getId, o -> o));

        LocalDate today = LocalDate.now();
        List<MedicineBatch> validBatches = batchRepository.findAll().stream()
                .filter(b -> medicineMap.containsKey(b.getMedicineId()))
                .filter(b -> b.getQuantityAvailable() > 0)
                .filter(b -> b.getStatus() != BatchStatus.EXPIRED && b.getStatus() != BatchStatus.QUARANTINED)
                .filter(b -> !b.getExpiryDate().isBefore(today))
                .toList();

        Map<String, List<MedicineBatch>> grouped = validBatches.stream()
                .collect(Collectors.groupingBy(b -> b.getOrganizationId() + ":" + b.getMedicineId()));

        List<AvailabilityResult> results = new ArrayList<>();
        for (List<MedicineBatch> group : grouped.values()) {
            MedicineBatch sample = group.get(0);
            Organization org = orgMap.get(sample.getOrganizationId());
            Medicine med = medicineMap.get(sample.getMedicineId());
            if (org == null || med == null) {
                continue;
            }
            double distance = GeoUtils.haversineKm(lat, lng, org.getLatitude(), org.getLongitude());
            if (distance > radiusKm) {
                continue;
            }

            int totalAvailable = group.stream().mapToInt(MedicineBatch::getQuantityAvailable).sum();
            LocalDate earliestExpiry = group.stream()
                    .map(MedicineBatch::getExpiryDate)
                    .min(LocalDate::compareTo)
                    .orElse(today);
            long daysToExpiry = ChronoUnit.DAYS.between(today, earliestExpiry);
            int maxThreshold = group.stream().mapToInt(MedicineBatch::getReorderThreshold).max().orElse(25);
            double minPrice = group.stream().mapToDouble(MedicineBatch::getUnitPriceInr).min().orElse(0.0);

            String stockStatus;
            if (daysToExpiry <= EXPIRING_SOON_DAYS && totalAvailable > maxThreshold) {
                stockStatus = "EXPIRING_SURPLUS";
            } else if (totalAvailable <= maxThreshold) {
                stockStatus = "LOW_STOCK";
            } else {
                stockStatus = "IN_STOCK";
            }

            results.add(new AvailabilityResult(
                    org.getId(),
                    org.getName(),
                    org.getType().name(),
                    org.getAddress(),
                    org.getCity(),
                    org.getLatitude(),
                    org.getLongitude(),
                    org.getOperatingHours(),
                    org.getPhone(),
                    distance,
                    med.getId(),
                    med.getGenericName(),
                    med.getBrandName(),
                    med.getAtcCode(),
                    med.getDosageForm(),
                    med.getStrength(),
                    med.getCdscoSchedule(),
                    totalAvailable,
                    earliestExpiry,
                    daysToExpiry,
                    minPrice,
                    stockStatus,
                    group.size()
            ));
        }

        results.sort(Comparator.comparingDouble(AvailabilityResult::distanceKm)
                .thenComparing(Comparator.comparingInt(AvailabilityResult::totalAvailable).reversed()));
        return results;
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.AVAILABILITY_CACHE, CacheConfig.SHORTAGE_CACHE}, allEntries = true)
    public int refreshExpiryStatuses() {
        LocalDate today = LocalDate.now();
        int updatedCount = 0;
        for (MedicineBatch batch : batchRepository.findAll()) {
            BatchStatus next = computeStatus(batch, today);
            if (batch.getStatus() != next && batch.getStatus() != BatchStatus.QUARANTINED) {
                batch.setStatus(next);
                batch.setUpdatedAt(Instant.now());
                batchRepository.save(batch);
                if (next == BatchStatus.EXPIRED) {
                    recordAudit(batch, AuditEventType.EXPIRED_FLAGGED, 0, "SYSTEM_SCHEDULER", null,
                            "Batch automatically flagged expired on " + today);
                }
                publishInventoryEvent(batch, "STATUS_" + next.name());
                updatedCount++;
            }
        }
        return updatedCount;
    }

    public BatchStatus computeStatus(MedicineBatch batch) {
        return computeStatus(batch, LocalDate.now());
    }

    private BatchStatus computeStatus(MedicineBatch batch, LocalDate today) {
        if (batch.getStatus() == BatchStatus.QUARANTINED) {
            return BatchStatus.QUARANTINED;
        }
        if (batch.getExpiryDate().isBefore(today)) {
            return BatchStatus.EXPIRED;
        }
        if (batch.getQuantityAvailable() <= 0 && batch.getQuantityReserved() <= 0) {
            return BatchStatus.DEPLETED;
        }
        long daysLeft = ChronoUnit.DAYS.between(today, batch.getExpiryDate());
        if (daysLeft <= EXPIRING_SOON_DAYS) {
            return BatchStatus.EXPIRING_SOON;
        }
        return BatchStatus.ACTIVE;
    }

    private void recordAudit(
            MedicineBatch batch,
            AuditEventType eventType,
            int delta,
            String actor,
            String referenceId,
            String notes) {
        BatchAuditEvent event = new BatchAuditEvent();
        event.setBatchId(batch.getId());
        event.setBatchNumber(batch.getBatchNumber());
        event.setOrganizationId(batch.getOrganizationId());
        event.setMedicineId(batch.getMedicineId());
        event.setEventType(eventType);
        event.setQuantityDelta(delta);
        event.setQuantityAfter(batch.getQuantityAvailable());
        event.setActor(actor);
        event.setReferenceId(referenceId);
        event.setNotes(notes);
        auditRepository.save(event);
    }

    private void publishInventoryEvent(MedicineBatch batch, String changeType) {
        eventPublisher.publishInventoryChanged(new InventoryChangedEvent(
                batch.getId(),
                batch.getBatchNumber(),
                batch.getOrganizationId(),
                batch.getMedicineId(),
                changeType,
                batch.getQuantityAvailable(),
                batch.getReorderThreshold(),
                batch.getExpiryDate(),
                Instant.now()
        ));
    }
}
