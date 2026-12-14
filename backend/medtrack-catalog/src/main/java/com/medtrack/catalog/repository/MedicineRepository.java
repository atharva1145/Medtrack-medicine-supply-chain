package com.medtrack.catalog.repository;

import com.medtrack.catalog.domain.Medicine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    List<Medicine> findByAtcCodeIgnoreCase(String atcCode);

    @Query("""
            SELECT m FROM Medicine m
            WHERE LOWER(m.genericName) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(m.brandName) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(m.atcCode) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(COALESCE(m.cdscoCode, '')) LIKE LOWER(CONCAT('%', :q, '%'))
            """)
    List<Medicine> search(@Param("q") String query);
}
