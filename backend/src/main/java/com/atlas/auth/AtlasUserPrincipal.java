package com.atlas.auth;

import com.atlas.organization.Organization;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class AtlasUserPrincipal implements UserDetails {
    private final UUID id;
    private final String email;
    private final String displayName;
    private final String passwordHash;
    private final UserRole role;
    private final UUID organizationId;
    private final String organizationName;

    public AtlasUserPrincipal(UserAccount user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.displayName = user.getDisplayName();
        this.passwordHash = user.getPasswordHash();
        this.role = user.getRole();
        Organization organization = user.getOrganization();
        this.organizationId = organization.getId();
        this.organizationName = organization.getName();
    }

    public UUID getId() { return id; }
    public String getDisplayName() { return displayName; }
    public UserRole getRole() { return role; }
    public UUID getOrganizationId() { return organizationId; }
    public String getOrganizationName() { return organizationName; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }
}
