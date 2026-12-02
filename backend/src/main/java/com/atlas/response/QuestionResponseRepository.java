package com.atlas.response;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface QuestionResponseRepository extends JpaRepository<QuestionResponse, UUID> {
    Optional<QuestionResponse> findByQuestionIdAndQuestionProjectOrganizationId(UUID questionId, UUID organizationId);

    @Query("""
        select r from QuestionResponse r
        where r.question.project.id = :projectId and r.question.project.organization.id = :organizationId
        """)
    List<QuestionResponse> findByProject(UUID projectId, UUID organizationId);

    @Query("""
        select r from QuestionResponse r
        where r.question.project.organization.id = :organizationId and r.status = :status
        order by r.submittedAt asc nulls last, r.updatedAt asc, r.id asc
        """)
    List<QuestionResponse> findQueue(UUID organizationId, ResponseStatus status);

    void deleteByQuestionId(UUID questionId);

    void deleteByQuestionProjectId(UUID projectId);
}
