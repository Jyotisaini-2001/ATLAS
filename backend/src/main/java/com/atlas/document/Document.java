package com.atlas.document;

import com.atlas.common.BaseEntity;
import com.atlas.organization.Organization;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "documents", indexes = {
    @Index(name = "idx_document_org_status", columnList = "organization_id,archived"),
    @Index(name = "idx_document_org_category", columnList = "organization_id,category")
})
public class Document extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false) Organization organization;
    @Column(nullable = false, length = 200) String title;
    @Column(nullable = false, length = 200) String fileName;
    @Column(nullable = false, length = 50, unique = true) String storageKey;
    @Column(nullable = false, length = 10) String format;
    @Column(nullable = false) long sizeBytes;
    @Column(nullable = false, length = 100) String category;
    @Column(length = 2000) String description;
    @Column(nullable = false) boolean archived;
    @Column(length = 50000) String extractedText;
    @Column(nullable = false) boolean textTruncated;
    // Nullable for documents uploaded before extraction statuses were introduced.
    @Column(length = 30) String extractionStatus;
    @Column(length = 500) String extractionMessage;

    @ElementCollection
    @CollectionTable(name = "document_tags", joinColumns = @JoinColumn(name = "document_id"),
        indexes = @Index(name = "idx_document_tags_owner", columnList = "document_id"))
    @Column(name = "tag", nullable = false, length = 50)
    @OrderColumn(name = "tag_order") @BatchSize(size = 100)
    List<String> tags = new ArrayList<>();

    public String getFileName() { return fileName; }
    public UUID getOrganizationId() { return organization.getId(); }
    void markEdited() { onUpdate(); }
}
