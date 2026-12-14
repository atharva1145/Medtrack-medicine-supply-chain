package com.medtrack.userpharmacy.controller;

import com.medtrack.common.security.JwtTokenProvider;
import com.medtrack.common.security.MedTrackPrincipal;
import com.medtrack.common.security.SecurityContextHelper;
import com.medtrack.userpharmacy.domain.UserAccount;
import com.medtrack.userpharmacy.domain.UserRole;
import com.medtrack.userpharmacy.dto.CreateUserRequest;
import com.medtrack.userpharmacy.service.OrganizationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final OrganizationService organizationService;
    private final JwtTokenProvider tokenProvider;

    public AuthController(OrganizationService organizationService, JwtTokenProvider tokenProvider) {
        this.organizationService = organizationService;
        this.tokenProvider = tokenProvider;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        UserAccount user = organizationService.authenticate(request.email(), request.password());
        return buildAuthResponse(user);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        UserAccount created = organizationService.registerUser(new CreateUserRequest(
                request.fullName(),
                request.email(),
                request.role() != null ? request.role() : UserRole.PATIENT,
                request.organizationId(),
                request.city(),
                request.password()
        ));
        return buildAuthResponse(created);
    }

    @GetMapping("/me")
    public MedTrackPrincipal me() {
        return SecurityContextHelper.currentPrincipal().orElse(null);
    }

    @GetMapping("/demo-accounts")
    public List<DemoAccountInfo> demoAccounts() {
        return organizationService.listUsers().stream()
                .map(u -> new DemoAccountInfo(u.getId(), u.getFullName(), u.getEmail(), u.getRole().name(), u.getOrganizationId()))
                .toList();
    }

    private AuthResponse buildAuthResponse(UserAccount user) {
        MedTrackPrincipal principal = new MedTrackPrincipal(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole().name(),
                user.getOrganizationId()
        );
        return new AuthResponse(tokenProvider.createToken(principal), principal);
    }

    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {
    }

    public record RegisterRequest(
            @NotBlank String fullName,
            @Email @NotBlank String email,
            @NotBlank String password,
            UserRole role,
            Long organizationId,
            String city
    ) {
    }

    public record AuthResponse(String token, MedTrackPrincipal user) {
    }

    public record DemoAccountInfo(Long id, String fullName, String email, String role, Long organizationId) {
    }
}
