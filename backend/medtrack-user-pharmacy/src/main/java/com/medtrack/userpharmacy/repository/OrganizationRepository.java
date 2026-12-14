package com.medtrack.userpharmacy.repository;

import com.medtrack.userpharmacy.domain.Organization;
import com.medtrack.userpharmacy.domain.OrganizationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
    List<Organization> findByType(OrganizationType type);
    List<Organization> findByCityIgnoreCase(String city);
    Optional<Organization> findByRegistrationNumber(String registrationNumber);
}
