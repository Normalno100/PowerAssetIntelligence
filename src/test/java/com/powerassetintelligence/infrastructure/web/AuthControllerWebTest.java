package com.powerassetintelligence.infrastructure.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.powerassetintelligence.infrastructure.security.JwtTokenProvider;
import com.powerassetintelligence.infrastructure.security.LoginRateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(controllers = AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(LoginRateLimiter.class)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "security.login-rate-limit.max-attempts=3",
        "security.login-rate-limit.window-seconds=60",
        "security.jwt.dev-username=admin",
        "security.jwt.dev-password=admin123"
})
class AuthControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtTokenProvider tokenProvider;

    private ResultActions postLogin(String clientIp, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .header("X-Real-IP", clientIp)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    void returns400ForBlankUsername() throws Exception {
        postLogin("198.51.100.1", "{\"username\":\" \",\"password\":\"admin123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.errors[0]").value("username: username must not be blank"));
    }

    @Test
    void returns400ForBlankPassword() throws Exception {
        postLogin("198.51.100.2", "{\"username\":\"admin\",\"password\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("password: password must not be blank"));
    }

    @Test
    void returns400ForNullFields() throws Exception {
        postLogin("198.51.100.3", "{\"username\":null,\"password\":null}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void returns400ForMissingBody() throws Exception {
        postLogin("198.51.100.4", "{}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void returns400ForMalformedJson() throws Exception {
        postLogin("198.51.100.5", "{")
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsTokenForValidDevCredentials() throws Exception {
        when(tokenProvider.generateToken("admin")).thenReturn("test-token");

        postLogin("198.51.100.6", "{\"username\":\"admin\",\"password\":\"admin123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("test-token"));
    }

    @Test
    void returns401ForUnknownUser() throws Exception {
        postLogin("198.51.100.7", "{\"username\":\"unknown\",\"password\":\"admin123\"}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returns429AfterTooManyAttemptsFromSameClient() throws Exception {
        String body = "{\"username\":\"admin\",\"password\":\"wrong\"}";
        postLogin("198.51.100.8", body).andExpect(status().isUnauthorized());
        postLogin("198.51.100.8", body).andExpect(status().isUnauthorized());
        postLogin("198.51.100.8", body).andExpect(status().isUnauthorized());

        postLogin("198.51.100.8", body)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        when(tokenProvider.generateToken("admin")).thenReturn("test-token");
        postLogin("198.51.100.9", "{\"username\":\"admin\",\"password\":\"admin123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("test-token"));
    }
}
