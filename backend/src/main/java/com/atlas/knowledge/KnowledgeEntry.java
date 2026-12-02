package com.atlas.knowledge;

import com.atlas.common.BaseEntity;
import com.atlas.organization.Organization;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "knowledge_entries", indexes = {
    @Index(name = "idx_knowledge_org_status", columnList = "organization_id,status"),
    @Index(name = "idx_knowledge_org_category", columnList = "organization_id,category")
})
public class KnowledgeEntry extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    Organization organization;

    @Column(nullable = false, length = 200) String title;
    @Column(nullable = false, length = 50000) String content;
    @Column(nullable = false, length = 100) String category;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    KnowledgeStatus status;

    @ElementCollection
    @CollectionTable(name = "knowledge_tags", joinColumns = @JoinColumn(name = "entry_id"),
        indexes = @Index(name = "idx_knowledge_tag_entry", columnList = "entry_id"))
    @Column(name = "tag", nullable = false, length = 50)
    @OrderColumn(name = "tag_order")
    @BatchSize(size = 100)
    List<String> tags = new ArrayList<>();

    @Column(length = 500) String sourceReference;
    LocalDate reviewDate;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_document_id")
    com.atlas.document.Document sourceDocument;

    // Collection-only changes do not trigger the entity's JPA update callback.
    void markEdited() { onUpdate(); }

    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getCategory() { return category; }
    public List<String> getTags() { return tags; }
}
