package com.medtrack.common.security;

public record MedTrackPrincipal(
        Long userId,
        String email,
        String fullName,
        String role,
        Long organizationId
) {
}
