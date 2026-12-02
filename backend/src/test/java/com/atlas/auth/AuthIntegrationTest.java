package com.atlas.auth;

import com.atlas.support.AuthSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
class AuthIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test void loginLogoutAndSessionProtection() throws Exception {
        mvc.perform(get("/api/rfps")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", AuthSupport.ADMIN_EMAIL, "password", "wrong-password"))))
            .andExpect(status().isUnauthorized());

        MockHttpSession session = AuthSupport.login(mvc, json);
        mvc.perform(get("/api/auth/me").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(AuthSupport.ADMIN_EMAIL))
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(jsonPath("$.organizationName").value("Local Development"));
        mvc.perform(get("/api/rfps").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/health")).andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/rfps").session(session)).andExpect(status().isUnauthorized());
    }

    @Test void registerCreatesMemberAndSignsIn() throws Exception {
        String email = "member-" + java.util.UUID.randomUUID() + "@atlas.test";
        var result = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "email", email, "password", "member-password", "displayName", "Team Member"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.role").value("MEMBER"))
            .andExpect(jsonPath("$.organizationName").value("Local Development"))
            .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        mvc.perform(get("/api/rfps").session(session)).andExpect(status().isOk());

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "email", email, "password", "member-password", "displayName", "Duplicate"))))
            .andExpect(status().isConflict());
    }
}
