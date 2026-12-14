package com.medtrack.inventory.controller;

import com.medtrack.inventory.domain.BatchAuditEvent;
import com.medtrack.inventory.domain.BatchStatus;
import com.medtrack.inventory.domain.MedicineBatch;
import com.medtrack.inventory.dto.AvailabilityResult;
import com.medtrack.inventory.dto.BatchTraceResponse;
import com.medtrack.inventory.dto.DispenseRequest;
import com.medtrack.inventory.dto.FefoDispenseRequest;
import com.medtrack.inventory.dto.FefoDispenseResponse;
import com.medtrack.inventory.dto.RecallRequest;
import com.medtrack.inventory.dto.RecallResponse;
import com.medtrack.inventory.dto.ReceiveBatchRequest;
import com.medtrack.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/batches")
    public List<MedicineBatch> listBatches(
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Long medicineId,
            @RequestParam(required = false) BatchStatus status) {
        return inventoryService.listBatches(organizationId, medicineId, status);
    }

    @GetMapping("/batches/{id}")
    public MedicineBatch getBatch(@PathVariable Long id) {
        return inventoryService.getBatch(id);
    }

    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicineBatch receiveBatch(@Valid @RequestBody ReceiveBatchRequest request) {
        return inventoryService.receiveBatch(request);
    }

    @PostMapping("/batches/{id}/dispense")
    public MedicineBatch dispense(@PathVariable Long id, @Valid @RequestBody DispenseRequest request) {
        return inventoryService.dispense(id, request);
    }

    @PostMapping("/organizations/{organizationId}/dispense")
    public FefoDispenseResponse dispenseFefo(
            @PathVariable Long organizationId,
            @Valid @RequestBody FefoDispenseRequest request) {
        return inventoryService.dispenseFefo(organizationId, request);
    }

    @PostMapping("/batches/recall/{batchNumber}")
    public RecallResponse recallBatch(
            @PathVariable String batchNumber,
            @Valid @RequestBody RecallRequest request) {
        return inventoryService.recallBatch(batchNumber, request.actor(), request.reason());
    }

    @GetMapping("/batches/{id}/audit")
    public List<BatchAuditEvent> getBatchAudit(@PathVariable Long id) {
        return inventoryService.getBatchAudit(id);
    }

    @GetMapping("/batches/trace/{batchNumber}")
    public BatchTraceResponse traceBatch(@PathVariable String batchNumber) {
        return inventoryService.traceByBatchNumber(batchNumber);
    }

    @GetMapping("/organizations/{organizationId}/audit")
    public List<BatchAuditEvent> organizationAudit(@PathVariable Long organizationId) {
        return inventoryService.getRecentOrganizationAudit(organizationId);
    }

    @GetMapping("/availability/search")
    public List<AvailabilityResult> searchAvailability(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "12.9716") double lat,
            @RequestParam(defaultValue = "77.5946") double lng,
            @RequestParam(defaultValue = "25") double radiusKm) {
        return inventoryService.searchAvailability(query, lat, lng, radiusKm);
    }
}
