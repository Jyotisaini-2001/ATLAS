package com.atlas.rfp;

import com.atlas.common.BaseEntity;
import com.atlas.organization.Organization;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "rfp_projects", indexes = {
    @Index(name = "idx_project_org", columnList = "organization_id"),
    @Index(name = "idx_project_deadline", columnList = "deadline")
})
public class RfpProject extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    Organization organization;
    @Column(nullable = false, length = 200) String title;
    @Column(nullable = false, length = 200) String customerName;
    @Column(length = 10000) String description;
    LocalDate deadline;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30)
    ProjectStatus status;

    public String getTitle() { return title; }
}
