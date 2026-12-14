package com.medtrack.userpharmacy.service;

import com.medtrack.common.exception.BusinessRuleException;
import com.medtrack.common.exception.ResourceNotFoundException;
import com.medtrack.common.geo.GeoUtils;
import com.medtrack.userpharmacy.domain.Organization;
import com.medtrack.userpharmacy.domain.OrganizationType;
import com.medtrack.userpharmacy.domain.UserAccount;
import com.medtrack.userpharmacy.dto.CreateOrganizationRequest;
import com.medtrack.userpharmacy.dto.CreateUserRequest;
import com.medtrack.userpharmacy.repository.OrganizationRepository;
import com.medtrack.userpharmacy.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final UserAccountRepository userAccountRepository;
    private final OsmGeocodingService geocodingService;
    private final PasswordEncoder passwordEncoder;

    public OrganizationService(
            OrganizationRepository organizationRepository,
            UserAccountRepository userAccountRepository,
            OsmGeocodingService geocodingService,
            PasswordEncoder passwordEncoder) {
        this.organizationRepository = organizationRepository;
        this.userAccountRepository = userAccountRepository;
        this.geocodingService = geocodingService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Organization registerOrganization(CreateOrganizationRequest request) {
        organizationRepository.findByRegistrationNumber(request.registrationNumber())
                .ifPresent(existing -> {
                    throw new BusinessRuleException("Organization with registration number already exists: "
                            + request.registrationNumber());
                });

        Organization org = new Organization();
        org.setName(request.name());
        org.setRegistrationNumber(request.registrationNumber());
        org.setType(request.type());
        org.setAddress(request.address());
        org.setCity(request.city());
        org.setState(request.state());
        org.setPostalCode(request.postalCode());
        org.setPhone(request.phone());
        org.setEmail(request.email());
        org.setOperatingHours(request.operatingHours() != null ? request.operatingHours() : "08:00 - 22:00");

        if (request.latitude() != null && request.longitude() != null) {
            org.setLatitude(request.latitude());
            org.setLongitude(request.longitude());
        } else {
            OsmGeocodingService.GeocodeResult geo = geocodingService.geocode(
                    request.address(), request.city(), request.state());
            org.setLatitude(geo.latitude());
            org.setLongitude(geo.longitude());
        }

        return organizationRepository.save(org);
    }

    public List<Organization> listOrganizations(OrganizationType type, String city) {
        if (type != null) {
            return organizationRepository.findByType(type);
        }
        if (city != null && !city.isBlank()) {
            return organizationRepository.findByCityIgnoreCase(city);
        }
        return organizationRepository.findAll();
    }

    public Organization getOrganization(Long id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found: " + id));
    }

    public List<Organization> findNearby(double lat, double lng, double radiusKm, OrganizationType type) {
        return organizationRepository.findAll().stream()
                .filter(org -> type == null || org.getType() == type)
                .filter(org -> GeoUtils.haversineKm(lat, lng, org.getLatitude(), org.getLongitude()) <= radiusKm)
                .sorted(Comparator.comparingDouble(
                        org -> GeoUtils.haversineKm(lat, lng, org.getLatitude(), org.getLongitude())))
                .toList();
    }

    @Transactional
    public UserAccount registerUser(CreateUserRequest request) {
        userAccountRepository.findByEmailIgnoreCase(request.email())
                .ifPresent(existing -> {
                    throw new BusinessRuleException("User already exists with email: " + request.email());
                });
        UserAccount account = new UserAccount();
        account.setFullName(request.fullName());
        account.setEmail(request.email());
        account.setRole(request.role());
        account.setOrganizationId(request.organizationId());
        account.setCity(request.city());
        String rawPassword = request.password() != null && !request.password().isBlank()
                ? request.password()
                : "medtrack123";
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        return userAccountRepository.save(account);
    }

    public UserAccount authenticate(String email, String rawPassword) {
        UserAccount user = userAccountRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new BusinessRuleException("Invalid credentials"));
        if (user.getPasswordHash() == null || !passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("Invalid credentials");
        }
        return user;
    }

    public List<UserAccount> listUsers() {
        return userAccountRepository.findAll();
    }
}
