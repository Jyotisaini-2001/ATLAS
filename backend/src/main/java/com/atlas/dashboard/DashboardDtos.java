package com.atlas.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class DashboardDtos {
    private DashboardDtos() {}

    public record StatusCount(String status, long count) {}
    public record ProjectMetrics(long total, long active, long completed, long questions,
        double completionRate, long overdue, long dueSoon, List<StatusCount> byStatus) {}
    public record LibraryMetrics(long documents, long documentsWithText, long archivedDocuments,
        long knowledgeEntries, long approvedKnowledge, long draftKnowledge, long outdatedKnowledge,
        long archivedKnowledge, long knowledgeReviewDue) {}
    public record ResponseMetrics(boolean available, Long pendingResponses, Long completedResponses,
        Long questionsAwaitingReview, String message) {}
    public record Deadline(UUID id, String title, String customerName, String status, LocalDate deadline) {}
    public record RecentItem(UUID id, UUID projectId, String type, String title, String status, Instant updatedAt) {}
    public record DashboardView(Instant generatedAt, LocalDate asOfDate, String timeZone, LocalDate deadlineWindowEnd,
        ProjectMetrics projects, LibraryMetrics library, ResponseMetrics responses,
        List<Deadline> deadlines, List<RecentItem> recentItems) {}
}
