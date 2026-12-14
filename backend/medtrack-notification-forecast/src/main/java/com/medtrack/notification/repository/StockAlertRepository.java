package com.medtrack.notification.repository;

import com.medtrack.notification.domain.AlertType;
import com.medtrack.notification.domain.StockAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockAlertRepository extends JpaRepository<StockAlert, Long> {
    List<StockAlert> findAllByOrderByCreatedAtDesc();
    List<StockAlert> findByAcknowledgedFalseOrderByCreatedAtDesc();
    boolean existsByOrganizationIdAndMedicineIdAndAlertTypeAndAcknowledgedFalse(
            Long organizationId, Long medicineId, AlertType alertType);
    boolean existsByRegionCityAndMedicineIdAndAlertTypeAndAcknowledgedFalse(
            String regionCity, Long medicineId, AlertType alertType);
}
