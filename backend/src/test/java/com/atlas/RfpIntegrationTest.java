package com.atlas;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL}",
    "spring.datasource.username=${TEST_DB_USERNAME}",
    "spring.datasource.password=${TEST_DB_PASSWORD}"
})
@AutoConfigureMockMvc
@Transactional
class RfpIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String project(String title) throws Exception {
        var result = mvc.perform(post("/api/rfps").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("title", title, "customerName", "Acme",
                "description", "A customer assessment", "deadline", "2027-01-20", "status", "DRAFT"))))
            .andExpect(status().isCreated()).andExpect(header().exists("Location"))
            .andReturn().getResponse().getContentAsString();
        return json.readTree(result).get("id").asText();
    }

    @Test void projectAndQuestionLifecycle() throws Exception {
        String id = project("Security review");
        mvc.perform(get("/api/rfps/" + id)).andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("Security review"))
            .andExpect(jsonPath("$.organization").doesNotExist());
        mvc.perform(put("/api/rfps/" + id).contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"title":"Updated review","customerName":"Acme","description":"Updated",
                 "status":"IN_PROGRESS","deadline":null}
                """))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        String result = mvc.perform(post("/api/rfps/" + id + "/questions").contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"section":"Security","questionText":"Do you support SSO?","displayOrder":1}
                """))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String questionId = json.readTree(result).get("id").asText();
        mvc.perform(put("/api/questions/" + questionId).contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"section":"Identity","questionText":"Which SSO protocols are supported?","displayOrder":2}
                """))
            .andExpect(status().isOk()).andExpect(jsonPath("$.section").value("Identity"));
        mvc.perform(get("/api/rfps/" + id + "/questions"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(delete("/api/questions/" + questionId)).andExpect(status().isNoContent());
        mvc.perform(get("/api/rfps/" + id + "/questions"))
            .andExpect(jsonPath("$.totalElements").value(0));
        // Add a child again to verify project deletion removes dependent questions.
        mvc.perform(post("/api/rfps/" + id + "/questions").contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"section":"Security","questionText":"Is data encrypted?","displayOrder":0}
                """))
            .andExpect(status().isCreated());
        mvc.perform(delete("/api/rfps/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/rfps/" + id)).andExpect(status().isNotFound());
    }

    @Test void searchFilteringPaginationAndValidation() throws Exception {
        String token = UUID.randomUUID().toString();
        project(token + " A"); project(token + " B");
        mvc.perform(get("/api/rfps").param("search", token).param("status", "DRAFT")
            .param("size", "1").param("page", "1").param("sort", "title"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.content[0].title").value(token + " B"));
        mvc.perform(get("/api/rfps").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/rfps").param("page", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/rfps").param("sort", "organization")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/rfps").param("status", "UNKNOWN")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/rfps").contentType(MediaType.APPLICATION_JSON)
            .content("{\"title\":\"  \",\"customerName\":\"Acme\",\"status\":\"DRAFT\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.title").exists());
        mvc.perform(get("/api/rfps/not-a-uuid")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/rfps/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test void healthChecksTheRealDatabase() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
            .andExpect(jsonPath("$.database").value("UP"));
    }
}
