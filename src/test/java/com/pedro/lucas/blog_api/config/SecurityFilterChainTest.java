package com.pedro.lucas.blog_api.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.pedro.lucas.blog_api.auth.AuthController;
import com.pedro.lucas.blog_api.auth.AuthService;
import com.pedro.lucas.blog_api.auth.DTOs.AuthResponse;
import com.pedro.lucas.blog_api.auth.DTOs.RegisterRequest;
import com.pedro.lucas.blog_api.auth.DTOs.UserResponse;
import com.pedro.lucas.blog_api.auth.Oauth.OAuthSucessHandler;
import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.jwt.JwtAuthenticationFilter;
import com.pedro.lucas.blog_api.auth.jwt.JwtService;

@WebMvcTest(AuthController.class)
@Import({
    Webconfig.class,
    JwtAuthenticationFilter.class,
    JwtService.class,
    SecurityFilterChainTest.OAuthClientConfig.class
})
@TestPropertySource(properties = {
    "jwt.secret=c2VjcmV0LWtleS1mb3ItdGVzdHMtMTIzNDU2Nzg5MDEyMzQ1Ng==",
    "jwt.expiration-ms=3600000",
    "front.url=http://localhost:4200"
})
class SecurityFilterChainTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private OAuthSucessHandler oAuthSucessHandler;

    @Test
    void protectedEndpoint_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/user"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_validBearerToken_returns200() throws Exception {
        // Given
        User user = User.builder()
            .username("reader")
            .name("Reader")
            .role(Role.VISITOR)
            .build();
        String token = jwtService.generateToken(user);

        // When-Then
        mockMvc.perform(get("/api/v1/auth/user")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk());
    }

    @Test
    void register_unauthenticated_returns201() throws Exception {
        // Given
        when(authService.register(any(RegisterRequest.class)))
            .thenReturn(new UserResponse(7, "reader", "Reader", Role.VISITOR));
        String requestJson = """
            {
                "name": "Reader",
                "username": "reader",
                "password": "password123"
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/register")
                .servletPath("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isCreated());
    }

    @Test
    void refresh_unauthenticated_returns200() throws Exception {
        // Given
        when(authService.refresh("refresh-token"))
            .thenReturn(new AuthResponse("access-token", "Bearer", 3600L, "new-refresh-token", 604800L));
        String requestJson = """
            {
                "refreshToken": "refresh-token"
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/refresh")
                .servletPath("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isOk());
    }

    @Test
    void logout_unauthenticated_returns204() throws Exception {
        // Given
        String requestJson = """
            {
                "refreshToken": "refresh-token"
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/logout")
                .servletPath("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isNoContent());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class OAuthClientConfig {

        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            ClientRegistration registration = ClientRegistration.withRegistrationId("google")
                .clientId("test-client")
                .clientSecret("test-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid", "email", "profile")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token")
                .jwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                .userNameAttributeName("sub")
                .build();
            return new InMemoryClientRegistrationRepository(registration);
        }
    }
}
