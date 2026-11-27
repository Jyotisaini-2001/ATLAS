package com.atlas.rfp;

import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionRepository extends JpaRepository<RfpQuestion, UUID> {
    Page<RfpQuestion> findByProjectId(UUID projectId, Pageable pageable);
    Optional<RfpQuestion> findByIdAndProjectOrganizationId(UUID id, UUID organizationId);
    void deleteByProjectId(UUID projectId);
}
