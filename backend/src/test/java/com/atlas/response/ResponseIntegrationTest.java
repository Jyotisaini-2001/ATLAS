package com.atlas.response;

import com.atlas.response.GeminiClient.KnowledgeExcerpt;
import com.atlas.support.AuthSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL}",
    "spring.datasource.username=${TEST_DB_USERNAME}",
    "spring.datasource.password=${TEST_DB_PASSWORD}",
    "atlas.admin-email=" + AuthSupport.ADMIN_EMAIL,
    "atlas.admin-password=" + AuthSupport.ADMIN_PASSWORD
})
@AutoConfigureMockMvc
@Transactional
@Import(ResponseIntegrationTest.StubGemini.class)
class ResponseIntegrationTest {
    @TestConfiguration
    static class StubGemini {
        @Bean @Primary
        GeminiClient geminiClient() {
            return new GeminiClient() {
                @Override public boolean isConfigured() { return true; }
                @Override public String generate(String questionText, List<KnowledgeExcerpt> excerpts) {
                    return "Draft answer for: " + questionText + " using " + excerpts.size() + " sources.";
                }
            };
        }
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private MockHttpSession session() throws Exception {
        return AuthSupport.login(mvc, json);
    }

    private String project(MockHttpSession session) throws Exception {
        var result = mvc.perform(post("/api/rfps").session(session).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("title", "Response project", "customerName", "Acme",
                    "description", "Answers", "deadline", "2027-01-20", "status", "DRAFT"))))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(result).get("id").asText();
    }

    private String question(MockHttpSession session, String projectId) throws Exception {
        var result = mvc.perform(post("/api/rfps/" + projectId + "/questions").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"section":"Security","questionText":"Which SSO protocols are supported?","displayOrder":0}
                    """))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(result).get("id").asText();
    }

    private void approvedKnowledge(MockHttpSession session) throws Exception {
        mvc.perform(post("/api/knowledge").session(session).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "title", "SSO support",
                    "content", "We support SAML and OIDC for enterprise SSO.",
                    "category", "Security",
                    "status", "APPROVED",
                    "tags", List.of("sso", "security"),
                    "sourceReference", "Security guide"))))
            .andExpect(status().isCreated());
    }

    @Test void generateSubmitApproveAndDashboardCounts() throws Exception {
        MockHttpSession session = session();
        approvedKnowledge(session);
        String projectId = project(session);
        String questionId = question(session, projectId);

        mvc.perform(post("/api/rfps/" + projectId + "/questions/" + questionId + "/generate").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.answerText").value(org.hamcrest.Matchers.containsString("SSO")));

        mvc.perform(put("/api/rfps/" + projectId + "/questions/" + questionId + "/response").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"answerText":"We support SAML and OIDC."}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DRAFT"));

        mvc.perform(post("/api/rfps/" + projectId + "/questions/" + questionId + "/response/submit").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("IN_REVIEW"));

        mvc.perform(get("/api/reviews/queue").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(get("/api/dashboard").session(session))
            .andExpect(jsonPath("$.responses.pendingResponses").value(0))
            .andExpect(jsonPath("$.responses.questionsAwaitingReview").value(1))
            .andExpect(jsonPath("$.responses.completedResponses").value(0));

        mvc.perform(post("/api/rfps/" + projectId + "/questions/" + questionId + "/response/claim").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reviewerName").isNotEmpty());

        mvc.perform(post("/api/rfps/" + projectId + "/questions/" + questionId + "/response/approve").session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Looks good\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(get("/api/rfps/" + projectId + "/questions/" + questionId + "/response/history").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.action=='APPROVED')]").isNotEmpty());

        mvc.perform(get("/api/dashboard").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.responses.available").value(true))
            .andExpect(jsonPath("$.responses.pendingResponses").value(0))
            .andExpect(jsonPath("$.responses.completedResponses").value(1))
            .andExpect(jsonPath("$.responses.questionsAwaitingReview").value(0));
    }

    @Test void requestChangesReturnsAnswerToAuthor() throws Exception {
        MockHttpSession session = session();
        approvedKnowledge(session);
        String projectId = project(session);
        String questionId = question(session, projectId);
        mvc.perform(post("/api/rfps/" + projectId + "/questions/" + questionId + "/generate").session(session))
            .andExpect(status().isOk());
        mvc.perform(post("/api/rfps/" + projectId + "/questions/" + questionId + "/response/submit").session(session))
            .andExpect(status().isOk());
        mvc.perform(post("/api/rfps/" + projectId + "/questions/" + questionId + "/response/request-changes")
                .session(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"Add protocol versions.\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CHANGES_REQUESTED"))
            .andExpect(jsonPath("$.reviewNote").value("Add protocol versions."));
        mvc.perform(get("/api/reviews/queue").session(session)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void generateRequiresApprovedKnowledge() throws Exception {
        MockHttpSession session = session();
        String projectId = project(session);
        String questionId = question(session, projectId);
        mvc.perform(post("/api/rfps/" + projectId + "/questions/" + questionId + "/generate").session(session))
            .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/rfps/" + projectId + "/questions/" + UUID.randomUUID() + "/response").session(session))
            .andExpect(status().isNotFound());
    }
}
