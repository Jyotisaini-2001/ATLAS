package com.atlas.config;

import com.atlas.organization.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DevelopmentOrganization implements ApplicationRunner {
    private final OrganizationRepository organizations;
    private final String name;
    public DevelopmentOrganization(OrganizationRepository organizations,
            @Value("${atlas.organization-name}") String name) {
        this.organizations = organizations;
        this.name = name;
    }
    @Override
    public void run(ApplicationArguments args) {
        if (organizations.findByName(name).isEmpty()) {
            organizations.save(new Organization(name));
        }
    }
    public Organization current() {
        return organizations.findByName(name).orElseThrow();
    }
}
