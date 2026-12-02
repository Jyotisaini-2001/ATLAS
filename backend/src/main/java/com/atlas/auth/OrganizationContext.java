package com.atlas.auth;

import com.atlas.organization.Organization;
import com.atlas.organization.OrganizationRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class OrganizationContext {
    private final OrganizationRepository organizations;

    public OrganizationContext(OrganizationRepository organizations) {
        this.organizations = organizations;
    }

    public AtlasUserPrincipal requirePrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AtlasUserPrincipal principal)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to continue.");
        }
        return principal;
    }

    public UUID organizationId() {
        return requirePrincipal().getOrganizationId();
    }

    public Organization organization() {
        return organizations.findById(organizationId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Organization not found."));
    }

    public UUID userId() {
        return requirePrincipal().getId();
    }
}
