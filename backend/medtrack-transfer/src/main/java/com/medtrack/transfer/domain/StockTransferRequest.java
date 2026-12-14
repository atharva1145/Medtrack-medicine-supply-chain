package com.medtrack.transfer.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "stock_transfer_requests")
public class StockTransferRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sourceOrganizationId;

    @Column(nullable = false)
    private Long targetOrganizationId;

    @Column(nullable = false)
    private Long medicineId;

    @Column(nullable = false)
    private Long sourceBatchId;

    @Column(nullable = false)
    private String batchNumber;

    @Column(nullable = false)
    private int quantityRequested;

    private Integer quantityApproved;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransferPriority priority = TransferPriority.ROUTINE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransferStatus status = TransferStatus.REQUESTED;

    @Column(length = 500)
    private String reason;

    private String requestedBy;
    private String approvedBy;

    private Long resultingBatchId;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    private Instant completedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSourceOrganizationId() { return sourceOrganizationId; }
    public void setSourceOrganizationId(Long sourceOrganizationId) { this.sourceOrganizationId = sourceOrganizationId; }
    public Long getTargetOrganizationId() { return targetOrganizationId; }
    public void setTargetOrganizationId(Long targetOrganizationId) { this.targetOrganizationId = targetOrganizationId; }
    public Long getMedicineId() { return medicineId; }
    public void setMedicineId(Long medicineId) { this.medicineId = medicineId; }
    public Long getSourceBatchId() { return sourceBatchId; }
    public void setSourceBatchId(Long sourceBatchId) { this.sourceBatchId = sourceBatchId; }
    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }
    public int getQuantityRequested() { return quantityRequested; }
    public void setQuantityRequested(int quantityRequested) { this.quantityRequested = quantityRequested; }
    public Integer getQuantityApproved() { return quantityApproved; }
    public void setQuantityApproved(Integer quantityApproved) { this.quantityApproved = quantityApproved; }
    public TransferPriority getPriority() { return priority; }
    public void setPriority(TransferPriority priority) { this.priority = priority; }
    public TransferStatus getStatus() { return status; }
    public void setStatus(TransferStatus status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public Long getResultingBatchId() { return resultingBatchId; }
    public void setResultingBatchId(Long resultingBatchId) { this.resultingBatchId = resultingBatchId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
