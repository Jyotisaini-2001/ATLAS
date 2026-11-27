package com.atlas.organization;

import com.atlas.common.BaseEntity;
import jakarta.persistence.*;

@Entity @Table(name = "organizations")
public class Organization extends BaseEntity {
    @Column(nullable = false, length = 200, unique = true)
    private String name;
    protected Organization() {}
    public Organization(String name) { this.name = name; }
    public String getName() { return name; }
}
