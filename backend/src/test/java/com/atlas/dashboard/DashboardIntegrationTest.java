package com.atlas.dashboard;

import com.atlas.auth.UserAccountRepository;
import com.atlas.organization.OrganizationRepository;
import com.atlas.support.AuthSupport;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL}", "spring.datasource.username=${TEST_DB_USERNAME}",
    "spring.datasource.password=${TEST_DB_PASSWORD}",
    "atlas.organization-name=Dashboard integration workspace",
    "atlas.admin-email=" + AuthSupport.DASHBOARD_ADMIN_EMAIL,
    "atlas.admin-password=" + AuthSupport.ADMIN_PASSWORD
})
@AutoConfigureMockMvc
@Transactional
@Import(DashboardIntegrationTest.FixedTime.class)
class DashboardIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-11-27T20:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);
    @TestConfiguration static class FixedTime {
        @Bean @Primary Clock testClock() { return Clock.fixed(NOW, ZoneId.of("Asia/Kolkata")); }
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired OrganizationRepository organizations;
    @Autowired UserAccountRepository users;
    RequestPostProcessor auth;
    UUID orgId;

    @BeforeEach void authenticate() {
        auth = AuthSupport.asUser(users, AuthSupport.DASHBOARD_ADMIN_EMAIL);
        orgId = organizations.findByName("Dashboard integration workspace").orElseThrow().getId();
    }

    private UUID project(UUID org, String status, LocalDate deadline) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into rfp_projects(id, organization_id, title, customer_name, status, deadline, created_at, updated_at)
            values (?, ?, ?, ?, ?, ?, ?, ?)
            """, id, org, "Project " + status, "Customer", status, deadline,
            java.sql.Timestamp.from(NOW.minusSeconds(300)), java.sql.Timestamp.from(NOW.minusSeconds(300)));
        return id;
    }

    private void question(UUID project) {
        jdbc.update("""
            insert into rfp_questions(id, project_id, section, question_text, display_order, created_at, updated_at)
            values (?, ?, 'Security', 'What are the requirements?', 0, ?, ?)
            """, UUID.randomUUID(), project, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW));
    }

    private UUID knowledge(UUID org, String status, LocalDate review) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into knowledge_entries(id, organization_id, title, content, category, status, review_date, created_at, updated_at)
            values (?, ?, 'Knowledge entry', 'Source content', 'General', ?, ?, ?, ?)
            """, id, org, status, review, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW));
        return id;
    }

    private UUID document(UUID org, boolean archived, String text, Instant updated) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into documents(id, organization_id, title, file_name, storage_key, format, size_bytes,
                category, archived, extracted_text, text_truncated, created_at, updated_at)
            values (?, ?, 'Document source', 'source.txt', ?, 'TXT', 20, 'General', ?, ?, false, ?, ?)
            """, id, org, UUID.randomUUID() + ".bin", archived, text,
            java.sql.Timestamp.from(updated), java.sql.Timestamp.from(updated));
        return id;
    }

    @Test void emptyWorkspaceReturnsZerosAndAvailableResponseMetrics() throws Exception {
        mvc.perform(get("/api/dashboard").with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.asOfDate").value("2026-11-28"))
            .andExpect(jsonPath("$.timeZone").value("Asia/Kolkata"))
            .andExpect(jsonPath("$.deadlineWindowEnd").value("2026-12-05"))
            .andExpect(jsonPath("$.projects.total").value(0))
            .andExpect(jsonPath("$.projects.active").value(0))
            .andExpect(jsonPath("$.projects.completionRate").value(0.0))
            .andExpect(jsonPath("$.projects.byStatus.length()").value(5))
            .andExpect(jsonPath("$.library.documents").value(0))
            .andExpect(jsonPath("$.library.knowledgeEntries").value(0))
            .andExpect(jsonPath("$.deadlines").isEmpty())
            .andExpect(jsonPath("$.recentItems").isEmpty())
            .andExpect(jsonPath("$.responses.available").value(true))
            .andExpect(jsonPath("$.responses.pendingResponses").value(0))
            .andExpect(jsonPath("$.responses.completedResponses").value(0))
            .andExpect(jsonPath("$.responses.questionsAwaitingReview").value(0));
    }

    @Test void countsStatusesDeadlinesAndLibraryUseDefinedBoundaries() throws Exception {
        UUID org = orgId;
        UUID overdue = project(org, "DRAFT", TODAY.minusDays(1));
        project(org, "IN_PROGRESS", TODAY);
        project(org, "UNDER_REVIEW", TODAY.plusDays(7));
        project(org, "APPROVED", TODAY.plusDays(8));
        UUID completed = project(org, "COMPLETED", TODAY.minusDays(2));
        project(org, "DRAFT", null);
        question(overdue); question(overdue); question(completed);
        document(org, false, "Readable", NOW); document(org, false, null, NOW);
        document(org, true, "Archived readable", NOW);
        knowledge(org, "DRAFT", TODAY); knowledge(org, "APPROVED", TODAY.minusDays(1));
        knowledge(org, "OUTDATED", TODAY.plusDays(1)); knowledge(org, "ARCHIVED", TODAY.minusDays(10));
        mvc.perform(get("/api/dashboard").with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.projects.total").value(6))
            .andExpect(jsonPath("$.projects.active").value(5))
            .andExpect(jsonPath("$.projects.completed").value(1))
            .andExpect(jsonPath("$.projects.completionRate").value(16.7))
            .andExpect(jsonPath("$.projects.questions").value(3))
            .andExpect(jsonPath("$.projects.overdue").value(1))
            .andExpect(jsonPath("$.projects.dueSoon").value(2))
            .andExpect(jsonPath("$.projects.byStatus[0].count").value(2))
            .andExpect(jsonPath("$.library.documents").value(2))
            .andExpect(jsonPath("$.library.documentsWithText").value(1))
            .andExpect(jsonPath("$.library.archivedDocuments").value(1))
            .andExpect(jsonPath("$.library.knowledgeEntries").value(3))
            .andExpect(jsonPath("$.library.approvedKnowledge").value(1))
            .andExpect(jsonPath("$.library.draftKnowledge").value(1))
            .andExpect(jsonPath("$.library.outdatedKnowledge").value(1))
            .andExpect(jsonPath("$.library.archivedKnowledge").value(1))
            .andExpect(jsonPath("$.library.knowledgeReviewDue").value(2))
            .andExpect(jsonPath("$.deadlines.length()").value(3))
            .andExpect(jsonPath("$.deadlines[0].id").value(overdue.toString()))
            .andExpect(jsonPath("$.deadlines[2].deadline").value("2026-12-05"));
    }

    @Test void foreignWorkspaceDataNeverAppearsInAggregatesOrFeeds() throws Exception {
        UUID foreign = UUID.randomUUID();
        jdbc.update("insert into organizations(id, name, created_at, updated_at) values (?, ?, ?, ?)",
            foreign, "Foreign dashboard " + foreign, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW));
        UUID project = project(foreign, "IN_PROGRESS", TODAY.minusDays(1)); question(project);
        document(foreign, false, "Private", NOW); knowledge(foreign, "APPROVED", TODAY);
        mvc.perform(get("/api/dashboard").with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.projects.total").value(0)).andExpect(jsonPath("$.projects.questions").value(0))
            .andExpect(jsonPath("$.projects.overdue").value(0)).andExpect(jsonPath("$.library.documents").value(0))
            .andExpect(jsonPath("$.library.knowledgeEntries").value(0)).andExpect(jsonPath("$.library.knowledgeReviewDue").value(0))
            .andExpect(jsonPath("$.deadlines").isEmpty()).andExpect(jsonPath("$.recentItems").isEmpty());
    }

    @Test void recentRecordsAreBoundedOrderedAndExposeLatestStateOnly() throws Exception {
        UUID org = orgId;
        UUID oldest = null;
        for (int i = 0; i < 9; i++) {
            UUID id = document(org, false, "Not exposed in feed", NOW.minusSeconds(100 - i));
            if (oldest == null) oldest = id;
        }
        jdbc.update("update documents set title = 'Latest archived source', archived = true, updated_at = ? where id = ?",
            java.sql.Timestamp.from(NOW), oldest);
        mvc.perform(get("/api/dashboard").with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.recentItems.length()").value(8))
            .andExpect(jsonPath("$.recentItems[0].id").value(oldest.toString()))
            .andExpect(jsonPath("$.recentItems[0].title").value("Latest archived source"))
            .andExpect(jsonPath("$.recentItems[0].status").value("ARCHIVED"))
            .andExpect(jsonPath("$.recentItems[0].extractedText").doesNotExist())
            .andExpect(jsonPath("$.recentItems[0].storageKey").doesNotExist());
    }

    @Test void deadlineFeedIsBoundedAndCompletionUpdatesOnNextRequest() throws Exception {
        UUID org = orgId;
        UUID project = project(org, "IN_PROGRESS", TODAY);
        for (int i = 1; i < 8; i++) project(org, "DRAFT", TODAY.minusDays(i));
        mvc.perform(get("/api/dashboard").with(auth)).andExpect(jsonPath("$.deadlines.length()").value(6))
            .andExpect(jsonPath("$.projects.overdue").value(7));
        jdbc.update("update rfp_projects set status = 'COMPLETED' where id = ?", project);
        mvc.perform(get("/api/dashboard").with(auth)).andExpect(jsonPath("$.projects.completed").value(1))
            .andExpect(jsonPath("$.projects.active").value(7)).andExpect(jsonPath("$.projects.completionRate").value(12.5))
            .andExpect(jsonPath("$.projects.dueSoon").value(0));
    }
}
