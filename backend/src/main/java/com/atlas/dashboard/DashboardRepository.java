package com.atlas.dashboard;

import static com.atlas.dashboard.DashboardDtos.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public DashboardRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<StatusCount> projectStatuses(UUID organizationId) {
        return jdbc.query("""
            select status, count(*) as total from rfp_projects
            where organization_id = :org group by status
            """, Map.of("org", organizationId), (row, index) -> new StatusCount(row.getString("status"), row.getLong("total")));
    }

    public record ProjectCounts(long questions, long overdue, long dueSoon) {}
    public ProjectCounts projectCounts(UUID organizationId, LocalDate today, LocalDate windowEnd) {
        return jdbc.queryForObject("""
            select
                (select count(*) from rfp_questions q join rfp_projects p on p.id = q.project_id
                    where p.organization_id = :org) as questions,
                (select count(*) from rfp_projects where organization_id = :org and status <> 'COMPLETED'
                    and deadline < :today) as overdue,
                (select count(*) from rfp_projects where organization_id = :org and status <> 'COMPLETED'
                    and deadline between :today and :windowEnd) as due_soon
            """, Map.of("org", organizationId, "today", today, "windowEnd", windowEnd),
            (row, index) -> new ProjectCounts(row.getLong("questions"), row.getLong("overdue"), row.getLong("due_soon")));
    }

    public LibraryMetrics library(UUID organizationId, LocalDate today) {
        return jdbc.queryForObject("""
            select d.*, k.* from
            (select count(*) filter (where not archived) as documents,
                count(*) filter (where not archived and extracted_text is not null) as with_text,
                count(*) filter (where archived) as archived_documents
             from documents where organization_id = :org) d
            cross join
            (select count(*) filter (where status <> 'ARCHIVED') as knowledge,
                count(*) filter (where status = 'APPROVED') as approved,
                count(*) filter (where status = 'DRAFT') as draft,
                count(*) filter (where status = 'OUTDATED') as outdated,
                count(*) filter (where status = 'ARCHIVED') as archived_knowledge,
                count(*) filter (where status <> 'ARCHIVED' and review_date <= :today) as review_due
             from knowledge_entries where organization_id = :org) k
            """, Map.of("org", organizationId, "today", today), (row, index) -> new LibraryMetrics(
                row.getLong("documents"), row.getLong("with_text"), row.getLong("archived_documents"),
                row.getLong("knowledge"), row.getLong("approved"), row.getLong("draft"), row.getLong("outdated"),
                row.getLong("archived_knowledge"), row.getLong("review_due")));
    }

    public record ResponseCounts(long pending, long completed, long awaitingReview) {}
    public ResponseCounts responseCounts(UUID organizationId) {
        return jdbc.queryForObject("""
            select
                count(*) filter (where r.status in ('DRAFT', 'CHANGES_REQUESTED', 'READY')) as pending,
                count(*) filter (where r.status = 'APPROVED') as completed,
                count(*) filter (where r.status = 'IN_REVIEW') as awaiting_review
            from question_responses r
            join rfp_questions q on q.id = r.question_id
            join rfp_projects p on p.id = q.project_id
            where p.organization_id = :org
            """, Map.of("org", organizationId),
            (row, index) -> new ResponseCounts(row.getLong("pending"), row.getLong("completed"),
                row.getLong("awaiting_review")));
    }

    public List<Deadline> deadlines(UUID organizationId, LocalDate windowEnd) {
        return jdbc.query("""
            select id, title, customer_name, status, deadline from rfp_projects
            where organization_id = :org and status <> 'COMPLETED' and deadline <= :windowEnd
            order by deadline, id limit 6
            """, Map.of("org", organizationId, "windowEnd", windowEnd), (row, index) -> new Deadline(
                row.getObject("id", UUID.class), row.getString("title"), row.getString("customer_name"),
                row.getString("status"), row.getObject("deadline", LocalDate.class)));
    }

    public List<RecentItem> recentItems(UUID organizationId) {
        // Latest state per record, not an audit/event log. Fetch no full document/knowledge text.
        return jdbc.query("""
            select * from (
                select id, null::uuid as project_id, 'PROJECT' as type, title, status, updated_at
                from rfp_projects where organization_id = :org
                union all
                select q.id, q.project_id, 'QUESTION', left(q.question_text, 160), null::varchar, q.updated_at
                from rfp_questions q join rfp_projects p on p.id = q.project_id where p.organization_id = :org
                union all
                select id, null::uuid, 'KNOWLEDGE', title, status, updated_at
                from knowledge_entries where organization_id = :org
                union all
                select id, null::uuid, 'DOCUMENT', title, case when archived then 'ARCHIVED' else 'ACTIVE' end, updated_at
                from documents where organization_id = :org
            ) items order by updated_at desc, type, id limit 8
            """, Map.of("org", organizationId), (row, index) -> new RecentItem(
                row.getObject("id", UUID.class), row.getObject("project_id", UUID.class), row.getString("type"),
                row.getString("title"), row.getString("status"), row.getTimestamp("updated_at").toInstant()));
    }
}
