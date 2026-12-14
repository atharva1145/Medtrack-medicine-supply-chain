package com.medtrack.common.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public final class SecurityContextHelper {

    private SecurityContextHelper() {
    }

    public static Optional<MedTrackPrincipal> currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof MedTrackPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    /**
     * Enforces facility-level isolation when an HTTP user with an assigned organizationId
     * performs an operational action. SYSTEM_ADMIN and non-HTTP system tasks are allowed.
     */
    public static void assertOrganizationAccess(Long targetOrganizationId) {
        currentPrincipal().ifPresent(principal -> {
            if ("SYSTEM_ADMIN".equals(principal.role())) {
                return;
            }
            if ("PATIENT".equals(principal.role())) {
                throw new AccessDeniedException("Patients cannot perform facility inventory or transfer operations");
            }
            if (principal.organizationId() != null && !principal.organizationId().equals(targetOrganizationId)) {
                throw new AccessDeniedException(
                        "Facility scope violation: account is bound to organization #" + principal.organizationId());
            }
        });
    }
}
