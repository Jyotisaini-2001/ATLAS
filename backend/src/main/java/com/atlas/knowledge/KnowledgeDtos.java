package com.atlas.knowledge;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class KnowledgeDtos {
    private KnowledgeDtos() {}

    public record EntryInput(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 50000) String content,
        @NotBlank @Size(max = 100) String category,
        @NotNull KnowledgeStatus status,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 50) String> tags,
        @Size(max = 500) String sourceReference,
        LocalDate reviewDate
    ) {}

    public record EntryView(UUID id, String title, String content, String category,
        KnowledgeStatus status, List<String> tags, String sourceType, String sourceReference,
        LocalDate reviewDate, Instant createdAt, Instant updatedAt, UUID sourceDocumentId, String sourceFileName) {
        static EntryView from(KnowledgeEntry entry) {
            return new EntryView(entry.getId(), entry.title, entry.content, entry.category,
                entry.status, List.copyOf(entry.tags), entry.sourceDocument == null ? "MANUAL" : "DOCUMENT", entry.sourceReference,
                entry.reviewDate, entry.getCreatedAt(), entry.getUpdatedAt(),
                entry.sourceDocument == null ? null : entry.sourceDocument.getId(),
                entry.sourceDocument == null ? null : entry.sourceDocument.getFileName());
        }
    }
}
