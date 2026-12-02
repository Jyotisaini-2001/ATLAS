package com.atlas.response;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ResponseDtos {
    private ResponseDtos() {}

    public record ResponseInput(@NotBlank @Size(max = 50000) String answerText) {}

    public record ReviewNoteInput(@Size(max = 2000) String note) {}

    public record ChangesRequestInput(@NotBlank @Size(max = 2000) String note) {}

    public record CitationView(UUID id, String title, String category) {}

    public record ReviewEventView(UUID id, String action, UUID actorUserId, String actorName,
            String note, Instant createdAt) {}

    public record ResponseView(UUID id, UUID questionId, UUID projectId, String projectTitle,
        String questionText, String section, String answerText, ResponseStatus status,
        String model, Instant generatedAt, UUID generatedByUserId,
        Instant submittedAt, UUID submittedByUserId, String submittedByName,
        UUID reviewerUserId, String reviewerName, Instant reviewedAt, String reviewNote,
        List<UUID> citedKnowledgeIds, List<CitationView> citations,
        Instant createdAt, Instant updatedAt) {}

    public record QueueItem(UUID responseId, UUID projectId, String projectTitle, UUID questionId,
        String section, String questionText, ResponseStatus status, Instant submittedAt,
        String submittedByName, String reviewerName) {}
}
