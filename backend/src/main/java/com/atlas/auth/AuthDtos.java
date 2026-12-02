package com.atlas.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(min = 8, max = 200) String password) {}

    public record RegisterRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(min = 8, max = 200) String password,
        @NotBlank @Size(max = 100) String displayName) {}

    public record UserView(UUID id, String email, String displayName, String role,
            UUID organizationId, String organizationName) {
        public static UserView from(AtlasUserPrincipal principal) {
            return new UserView(principal.getId(), principal.getUsername(), principal.getDisplayName(),
                principal.getRole().name(), principal.getOrganizationId(), principal.getOrganizationName());
        }
    }
}
