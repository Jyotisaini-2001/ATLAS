package com.atlas.rfp;

import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ProjectRepository extends JpaRepository<RfpProject, UUID>, JpaSpecificationExecutor<RfpProject> {
    Optional<RfpProject> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
