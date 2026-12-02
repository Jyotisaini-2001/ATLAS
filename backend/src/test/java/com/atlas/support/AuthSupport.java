package com.atlas.support;

import com.atlas.auth.AtlasUserPrincipal;
import com.atlas.auth.UserAccountRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public final class AuthSupport {
    public static final String ADMIN_EMAIL = "admin@atlas.test";
    public static final String ADMIN_PASSWORD = "test-password-change-me";
    public static final String DASHBOARD_ADMIN_EMAIL = "dashboard-admin@atlas.test";

    private AuthSupport() {}

    public static RequestPostProcessor asUser(UserAccountRepository users, String email) {
        var account = users.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new IllegalStateException("Bootstrap user missing: " + email));
        account.getOrganization().getName();
        return user(new AtlasUserPrincipal(account));
    }

    public static RequestPostProcessor asAdmin(UserAccountRepository users) {
        return asUser(users, ADMIN_EMAIL);
    }

    public static MockHttpSession login(MockMvc mvc, ObjectMapper json) throws Exception {
        return login(mvc, json, ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    public static MockHttpSession login(MockMvc mvc, ObjectMapper json, String email, String password) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password))))
            .andExpect(status().isOk())
            .andReturn().getRequest().getSession(false);
    }
}
