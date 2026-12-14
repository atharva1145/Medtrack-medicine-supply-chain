package com.medtrack.inventory.repository;

import com.medtrack.inventory.domain.BatchStatus;
import com.medtrack.inventory.domain.MedicineBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface MedicineBatchRepository extends JpaRepository<MedicineBatch, Long> {
    List<MedicineBatch> findByOrganizationId(Long organizationId);
    List<MedicineBatch> findByMedicineId(Long medicineId);
    List<MedicineBatch> findByBatchNumberIgnoreCase(String batchNumber);
    List<MedicineBatch> findByParentBatchId(Long parentBatchId);
    List<MedicineBatch> findByOrganizationIdAndMedicineId(Long organizationId, Long medicineId);
    List<MedicineBatch> findByExpiryDateBeforeAndStatusNot(LocalDate date, BatchStatus excludedStatus);
}
