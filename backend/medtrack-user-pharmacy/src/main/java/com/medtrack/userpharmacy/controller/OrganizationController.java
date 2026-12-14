package com.medtrack.userpharmacy.controller;

import com.medtrack.userpharmacy.domain.Organization;
import com.medtrack.userpharmacy.domain.OrganizationType;
import com.medtrack.userpharmacy.domain.UserAccount;
import com.medtrack.userpharmacy.dto.CreateOrganizationRequest;
import com.medtrack.userpharmacy.dto.CreateUserRequest;
import com.medtrack.userpharmacy.service.OrganizationService;
import com.medtrack.userpharmacy.service.OsmGeocodingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class OrganizationController {

    private final OrganizationService organizationService;
    private final OsmGeocodingService geocodingService;

    public OrganizationController(OrganizationService organizationService, OsmGeocodingService geocodingService) {
        this.organizationService = organizationService;
        this.geocodingService = geocodingService;
    }

    @GetMapping("/organizations")
    public List<Organization> listOrganizations(
            @RequestParam(required = false) OrganizationType type,
            @RequestParam(required = false) String city) {
        return organizationService.listOrganizations(type, city);
    }

    @GetMapping("/organizations/{id}")
    public Organization getOrganization(@PathVariable Long id) {
        return organizationService.getOrganization(id);
    }

    @GetMapping("/organizations/nearby")
    public List<Organization> findNearby(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "15") double radiusKm,
            @RequestParam(required = false) OrganizationType type) {
        return organizationService.findNearby(lat, lng, radiusKm, type);
    }

    @PostMapping("/organizations")
    @ResponseStatus(HttpStatus.CREATED)
    public Organization registerOrganization(@Valid @RequestBody CreateOrganizationRequest request) {
        return organizationService.registerOrganization(request);
    }

    @GetMapping("/geocode")
    public OsmGeocodingService.GeocodeResult geocode(
            @RequestParam String address,
            @RequestParam String city,
            @RequestParam(defaultValue = "Karnataka") String state) {
        return geocodingService.geocode(address, city, state);
    }

    @GetMapping("/users")
    public List<UserAccount> listUsers() {
        return organizationService.listUsers();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserAccount registerUser(@Valid @RequestBody CreateUserRequest request) {
        return organizationService.registerUser(request);
    }
}
