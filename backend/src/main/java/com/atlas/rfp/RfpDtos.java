package com.atlas.rfp;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Page;

public final class RfpDtos {
    private RfpDtos() {}
    public record ProjectInput(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 200) String customerName,
        @Size(max = 10000) String description,
        LocalDate deadline,
        @NotNull ProjectStatus status) {}
    public record ProjectView(UUID id, String title, String customerName, String description,
        LocalDate deadline, ProjectStatus status, Instant createdAt, Instant updatedAt) {
        static ProjectView from(RfpProject p) {
            return new ProjectView(p.getId(), p.title, p.customerName, p.description,
                p.deadline, p.status, p.getCreatedAt(), p.getUpdatedAt());
        }
    }
    public record QuestionInput(
        @NotBlank @Size(max = 200) String section,
        @NotBlank @Size(max = 10000) String questionText,
        @NotNull @Min(0) Integer displayOrder) {}
    public record QuestionView(UUID id, UUID projectId, String section, String questionText,
        int displayOrder, Instant createdAt, Instant updatedAt) {
        static QuestionView from(RfpQuestion q) {
            return new QuestionView(q.getId(), q.project.getId(), q.section,
                q.questionText, q.displayOrder, q.getCreatedAt(), q.getUpdatedAt());
        }
    }
    public record PageView<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        static <T> PageView<T> from(Page<T> page) {
            return new PageView<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
        }
    }
}
