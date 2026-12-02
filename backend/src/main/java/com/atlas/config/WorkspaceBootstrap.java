package com.atlas.config;

import com.atlas.auth.UserAccount;
import com.atlas.auth.UserAccountRepository;
import com.atlas.auth.UserRole;
import com.atlas.organization.Organization;
import com.atlas.organization.OrganizationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class WorkspaceBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(WorkspaceBootstrap.class);

    private final OrganizationRepository organizations;
    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String organizationName;
    private final String adminEmail;
    private final String adminPassword;

    public WorkspaceBootstrap(OrganizationRepository organizations, UserAccountRepository users,
            PasswordEncoder passwordEncoder,
            @Value("${atlas.organization-name}") String organizationName,
            @Value("${atlas.admin-email:}") String adminEmail,
            @Value("${atlas.admin-password:}") String adminPassword) {
        this.organizations = organizations;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.organizationName = organizationName;
        this.adminEmail = adminEmail == null ? "" : adminEmail.trim();
        this.adminPassword = adminPassword == null ? "" : adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        Organization organization = organizations.findByName(organizationName)
            .orElseGet(() -> organizations.save(new Organization(organizationName)));

        if (!StringUtils.hasText(adminEmail)) {
            log.warn("ATLAS_ADMIN_EMAIL is not set; no bootstrap admin will be created. Login will fail until a user exists.");
            return;
        }
        if (!StringUtils.hasText(adminPassword) || adminPassword.length() < 8) {
            throw new IllegalStateException("ATLAS_ADMIN_PASSWORD must be set to at least 8 characters when ATLAS_ADMIN_EMAIL is configured.");
        }
        if (users.existsByEmailIgnoreCase(adminEmail)) {
            return;
        }
        users.save(new UserAccount(organization, adminEmail.toLowerCase(), "ATLAS Admin",
            passwordEncoder.encode(adminPassword), UserRole.ADMIN));
        log.info("Created bootstrap admin user for workspace '{}'.", organizationName);
    }
}
