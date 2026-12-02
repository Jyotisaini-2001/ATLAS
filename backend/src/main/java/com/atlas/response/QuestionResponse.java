package com.atlas.response;

import com.atlas.common.BaseEntity;
import com.atlas.rfp.RfpQuestion;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "question_responses", indexes = {
    @Index(name = "idx_response_question", columnList = "question_id", unique = true),
    @Index(name = "idx_response_status", columnList = "status")
})
public class QuestionResponse extends BaseEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false, unique = true)
    RfpQuestion question;

    @Column(nullable = false, length = 50000)
    String answerText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    ResponseStatus status;

    @Column(length = 100)
    String model;

    Instant generatedAt;

    UUID generatedByUserId;

    Instant submittedAt;

    UUID submittedByUserId;

    UUID reviewerUserId;

    Instant reviewedAt;

    @Column(length = 2000)
    String reviewNote;

    @ElementCollection
    @CollectionTable(name = "response_citations", joinColumns = @JoinColumn(name = "response_id"),
        indexes = @Index(name = "idx_response_citation", columnList = "response_id"))
    @Column(name = "knowledge_id", nullable = false)
    @OrderColumn(name = "citation_order")
    @BatchSize(size = 50)
    List<UUID> citedKnowledgeIds = new ArrayList<>();

    public RfpQuestion getQuestion() { return question; }
    public String getAnswerText() { return answerText; }
    public ResponseStatus getStatus() { return status; }
    public String getModel() { return model; }
    public Instant getGeneratedAt() { return generatedAt; }
    public UUID getGeneratedByUserId() { return generatedByUserId; }
    public Instant getSubmittedAt() { return submittedAt; }
    public UUID getSubmittedByUserId() { return submittedByUserId; }
    public UUID getReviewerUserId() { return reviewerUserId; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getReviewNote() { return reviewNote; }
    public List<UUID> getCitedKnowledgeIds() { return citedKnowledgeIds; }
}
