package com.atlas.document;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class DocumentDtos {
    private DocumentDtos() {}

    public record Metadata(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 100) String category,
        @Size(max = 2000) String description,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 50) String> tags
    ) {}

    public record DocumentView(UUID id, String title, String fileName, String format, long sizeBytes,
        String category, String description, List<String> tags, boolean archived,
        String textStatus, boolean textTruncated, Instant createdAt, Instant updatedAt, String extractionMessage) {
        static DocumentView from(Document document) {
            return new DocumentView(document.getId(), document.title, document.fileName, document.format,
                document.sizeBytes, document.category, document.description, List.copyOf(document.tags),
                document.archived, document.extractionStatus != null ? document.extractionStatus
                    : document.extractedText == null ? "STORED" : "TEXT_READY",
                document.textTruncated, document.getCreatedAt(), document.getUpdatedAt(), document.extractionMessage);
        }
    }

    public record DocumentDetail(DocumentView document, String extractedText) {}
}
