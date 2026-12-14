package com.medtrack.notification.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "demand_history")
public class DemandHistoryRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long organizationId;

    @Column(nullable = false)
    private Long medicineId;

    @Column(nullable = false)
    private LocalDate recordDate;

    @Column(nullable = false)
    private int unitsDispensed;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getMedicineId() { return medicineId; }
    public void setMedicineId(Long medicineId) { this.medicineId = medicineId; }
    public LocalDate getRecordDate() { return recordDate; }
    public void setRecordDate(LocalDate recordDate) { this.recordDate = recordDate; }
    public int getUnitsDispensed() { return unitsDispensed; }
    public void setUnitsDispensed(int unitsDispensed) { this.unitsDispensed = unitsDispensed; }
}
