package com.atlas.knowledge;

import com.atlas.auth.UserAccountRepository;
import com.atlas.organization.Organization;
import com.atlas.organization.OrganizationRepository;
import com.atlas.support.AuthSupport;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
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
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL}",
    "spring.datasource.username=${TEST_DB_USERNAME}",
    "spring.datasource.password=${TEST_DB_PASSWORD}",
    "atlas.admin-email=" + AuthSupport.ADMIN_EMAIL,
    "atlas.admin-password=" + AuthSupport.ADMIN_PASSWORD
})
@AutoConfigureMockMvc
@Transactional
class KnowledgeIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired KnowledgeRepository entries;
    @Autowired OrganizationRepository organizations;
    @Autowired UserAccountRepository users;
    RequestPostProcessor auth;

    @BeforeEach void authenticate() {
        auth = AuthSupport.asAdmin(users);
    }

    private Map<String, Object> input(String title, String category, String status) {
        return Map.of("title", title, "content", " SAML and OIDC depend on the customer's plan. ",
            "category", category, "status", status, "tags", List.of(" SSO ", "security", "sso"),
            "sourceReference", " Product guide, section 2 ", "reviewDate", "2027-02-01");
    }

    private JsonNode create(String title, String category, String entryStatus) throws Exception {
        var result = mvc.perform(post("/api/knowledge").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(input(title, category, entryStatus))).with(auth))
            .andExpect(status().isCreated()).andReturn().getResponse();
        var entry = json.readTree(result.getContentAsString());
        assertEquals("/api/knowledge/" + entry.get("id").asText(), result.getHeader("Location"));
        return entry;
    }

    @Test void createEditArchiveAndRestorePreserveContent() throws Exception {
        var created = create(" SSO support ", " Security ", "DRAFT");
        String id = created.get("id").asText();
        assertEquals("SSO support", created.get("title").asText());
        assertEquals(2, created.get("tags").size());
        assertEquals("sso", created.get("tags").get(0).asText());
        assertEquals("MANUAL", created.get("sourceType").asText());
        assertFalse(created.has("organization"));

        mvc.perform(put("/api/knowledge/" + id).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(input("Updated SSO support", "Identity", "APPROVED"))).with(auth))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(delete("/api/knowledge/" + id).with(auth)).andExpect(status().isNoContent());
        mvc.perform(get("/api/knowledge/" + id).with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ARCHIVED"))
            .andExpect(jsonPath("$.content").value(created.get("content").asText()))
            .andExpect(jsonPath("$.tags.length()").value(2));
        mvc.perform(get("/api/knowledge").param("search", "Updated SSO support").with(auth))
            .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/knowledge").param("status", "ARCHIVED").param("search", "Updated SSO support").with(auth))
            .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(put("/api/knowledge/" + id).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(input("Restored SSO support", "Identity", "DRAFT"))).with(auth))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DRAFT"));
        mvc.perform(get("/api/knowledge/categories").with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$[0]").value("Identity"));
        assertTrue(entries.existsById(UUID.fromString(id)));
    }

    @Test void filtersPaginationAndTagSearchDoNotDuplicateEntries() throws Exception {
        String category = "Security " + UUID.randomUUID();
        create("First policy", category, "APPROVED");
        create("Second policy", category, "APPROVED");
        create("Unapproved policy", category, "DRAFT");
        mvc.perform(get("/api/knowledge").param("category", category.toLowerCase())
            .param("status", "APPROVED").param("search", "s").param("tag", " SSO ")
            .param("size", "1").param("page", "1").param("sort", "title").with(auth))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.content[0].title").value("Second policy"));
        // Search also matches content and tags, even when the title has no matching text.
        mvc.perform(get("/api/knowledge").param("category", category).param("search", "OIDC").with(auth))
            .andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(get("/api/knowledge").param("category", category).param("search", "sso").with(auth))
            .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test void searchTreatsWildcardsLiterally() throws Exception {
        String category = "Literal " + UUID.randomUUID();
        create("100%_coverage", category, "DRAFT");
        create("100 percent coverage", category, "DRAFT");
        mvc.perform(get("/api/knowledge").param("category", category).param("search", "%_").with(auth))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].title").value("100%_coverage"));
    }

    @Test void changingOnlyTagsUpdatesTheModificationTime() throws Exception {
        var created = create("Policy", "Security", "DRAFT");
        var updated = new java.util.HashMap<>(input("Policy", "Security", "DRAFT"));
        updated.put("tags", List.of("new-tag"));
        var result = mvc.perform(put("/api/knowledge/" + created.get("id").asText())
            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(updated)).with(auth))
            .andExpect(status().isOk()).andExpect(jsonPath("$.tags[0]").value("new-tag"))
            .andReturn().getResponse().getContentAsString();
        assertTrue(java.time.Instant.parse(json.readTree(result).get("updatedAt").asText())
            .isAfter(java.time.Instant.parse(created.get("updatedAt").asText())),
            "Tag-only edits must move the entry's recently updated timestamp forward");
    }

    @Test void otherOrganizationsCannotBeReadChangedOrArchived() throws Exception {
        var org = organizations.saveAndFlush(new Organization("Other " + UUID.randomUUID()));
        var privateEntry = new KnowledgeEntry();
        privateEntry.organization = org;
        privateEntry.title = "Other workspace knowledge";
        privateEntry.content = "Private information";
        privateEntry.category = "Other-only category";
        privateEntry.status = KnowledgeStatus.APPROVED;
        var id = entries.saveAndFlush(privateEntry).getId();
        mvc.perform(get("/api/knowledge/" + id).with(auth)).andExpect(status().isNotFound());
        mvc.perform(put("/api/knowledge/" + id).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(input("Changed", "Other", "DRAFT"))).with(auth))
            .andExpect(status().isNotFound());
        mvc.perform(delete("/api/knowledge/" + id).with(auth)).andExpect(status().isNotFound());
        mvc.perform(get("/api/knowledge").param("search", "Other workspace knowledge").with(auth))
            .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/knowledge/categories").with(auth)).andExpect(content().json("[]"));
    }

    @Test void invalidInputAndMissingEntriesReturnClearErrors() throws Exception {
        mvc.perform(post("/api/knowledge").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(input("   ", "Security", "DRAFT"))).with(auth))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.title").exists());
        mvc.perform(post("/api/knowledge").contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"title":"Policy","content":"Content","category":"Security","status":"DRAFT","tags":[" "]}
                """).with(auth))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/knowledge").param("size", "101").with(auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/knowledge").param("page", "-1").with(auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/knowledge").param("status", "UNKNOWN").with(auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/knowledge").param("sort", "content").with(auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/knowledge/not-a-uuid").with(auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/knowledge/" + UUID.randomUUID()).with(auth)).andExpect(status().isNotFound());
    }
}
