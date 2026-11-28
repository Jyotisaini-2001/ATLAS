package com.atlas.knowledge;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;

public interface KnowledgeRepository extends JpaRepository<KnowledgeEntry, UUID>, JpaSpecificationExecutor<KnowledgeEntry> {
    Optional<KnowledgeEntry> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Query("select distinct e.category from KnowledgeEntry e where e.organization.id = :organizationId order by e.category")
    List<String> findCategories(UUID organizationId);
}
