package com.atlas.document;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;

public interface DocumentRepository extends JpaRepository<Document, UUID>, JpaSpecificationExecutor<Document> {
    Optional<Document> findByIdAndOrganization_Id(UUID id, UUID organizationId);
}
