package com.powerassetintelligence.infrastructure.security;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.powerassetintelligence.infrastructure.web.HomeController;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = HomeController.class)
@Import(SecurityConfiguration.class)
@AutoConfigureMockMvc
@ActiveProfiles("secured")
class SecurityConfigurationSecuredTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtTokenProvider tokenProvider;

    private void stubValidToken() {
        when(tokenProvider.isTokenValid("valid-token")).thenReturn(true);
        when(tokenProvider.getUsernameFromToken("valid-token")).thenReturn("admin");
        when(tokenProvider.getRolesFromToken("valid-token")).thenReturn(List.of("USER"));
    }

    @Test
    void rootWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rootWithValidJwtReturns200() throws Exception {
        stubValidToken();

        mockMvc.perform(get("/").header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk());
    }

    @Test
    void basicAuthIsNotAccepted() throws Exception {
        mockMvc.perform(get("/").header("Authorization", "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void actuatorHealthIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isNotFound());
    }

    @Test
    void actuatorPrometheusIsPublicForScraping() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isNotFound());
    }

    @Test
    void actuatorInfoAndMetricsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void actuatorMetricsIsReachableWithValidJwt() throws Exception {
        stubValidToken();

        mockMvc.perform(get("/actuator/metrics").header("Authorization", "Bearer valid-token"))
                .andExpect(status().isNotFound());
    }

    @Test
    void swaggerAndApiDocsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerIsReachableWithValidJwt() throws Exception {
        stubValidToken();

        mockMvc.perform(get("/swagger-ui/index.html").header("Authorization", "Bearer valid-token"))
                .andExpect(status().isNotFound());
    }

    @Test
    void loginEndpointRemainsPublic() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/auth/login"))
                .andExpect(status().isNotFound());
    }
}
