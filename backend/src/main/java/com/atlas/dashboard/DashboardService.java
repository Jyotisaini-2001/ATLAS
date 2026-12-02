package com.atlas.dashboard;

import com.atlas.auth.OrganizationContext;
import com.atlas.rfp.ProjectStatus;
import static com.atlas.dashboard.DashboardDtos.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class DashboardService {
    private final DashboardRepository repository;
    private final OrganizationContext organization;
    private final Clock clock;

    public DashboardService(DashboardRepository repository, OrganizationContext organization, Clock clock) {
        this.repository = repository; this.organization = organization; this.clock = clock;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DashboardView overview() {
        UUID organizationId = organization.organizationId();
        LocalDate today = LocalDate.now(clock);
        LocalDate windowEnd = today.plusDays(7);
        var counts = new EnumMap<ProjectStatus, Long>(ProjectStatus.class);
        for (var status : ProjectStatus.values()) counts.put(status, 0L);
        for (var item : repository.projectStatuses(organizationId)) counts.put(ProjectStatus.valueOf(item.status()), item.count());
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        long completed = counts.get(ProjectStatus.COMPLETED);
        var projectCounts = repository.projectCounts(organizationId, today, windowEnd);
        var responseCounts = repository.responseCounts(organizationId);
        var projects = new ProjectMetrics(total, total - completed, completed, projectCounts.questions(),
            total == 0 ? 0 : Math.round(completed * 1000.0 / total) / 10.0,
            projectCounts.overdue(), projectCounts.dueSoon(), counts.entrySet().stream()
                .map(item -> new StatusCount(item.getKey().name(), item.getValue())).toList());
        return new DashboardView(clock.instant(), today, clock.getZone().getId(), windowEnd,
            projects, repository.library(organizationId, today),
            new ResponseMetrics(true, responseCounts.pending(), responseCounts.completed(),
                responseCounts.awaitingReview(),
                "Pending means draft or changes requested. Awaiting review are submitted answers. Completed means approved."),
            repository.deadlines(organizationId, windowEnd), repository.recentItems(organizationId));
    }
}
