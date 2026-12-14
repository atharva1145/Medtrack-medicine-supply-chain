package com.medtrack.notification.repository;

import com.medtrack.notification.domain.DemandHistoryRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DemandHistoryRepository extends JpaRepository<DemandHistoryRecord, Long> {
    List<DemandHistoryRecord> findByOrganizationIdAndMedicineIdOrderByRecordDateAsc(Long organizationId, Long medicineId);
    List<DemandHistoryRecord> findByMedicineIdOrderByRecordDateAsc(Long medicineId);
    List<DemandHistoryRecord> findByOrganizationIdOrderByRecordDateAsc(Long organizationId);
}
