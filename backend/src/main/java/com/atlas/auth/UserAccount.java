package com.atlas.auth;

import com.atlas.common.BaseEntity;
import com.atlas.organization.Organization;
import jakarta.persistence.*;

@Entity
@Table(name = "users", indexes = {
    @Index(name = "idx_users_org", columnList = "organization_id"),
    @Index(name = "idx_users_email", columnList = "email", unique = true)
})
public class UserAccount extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    Organization organization;

    @Column(nullable = false, length = 320, unique = true)
    String email;

    @Column(nullable = false, length = 100)
    String displayName;

    @Column(nullable = false, length = 100)
    String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    UserRole role;

    protected UserAccount() {}

    public UserAccount(Organization organization, String email, String displayName, String passwordHash, UserRole role) {
        this.organization = organization;
        this.email = email;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public Organization getOrganization() { return organization; }
    public String getEmail() { return email; }
    public String getDisplayName() { return displayName; }
    public String getPasswordHash() { return passwordHash; }
    public UserRole getRole() { return role; }
}
