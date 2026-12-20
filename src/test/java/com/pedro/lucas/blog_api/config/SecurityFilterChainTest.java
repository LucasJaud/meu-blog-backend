package com.pedro.lucas.blog_api.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pedro.lucas.blog_api.auth.AuthController;
import com.pedro.lucas.blog_api.auth.AuthService;
import com.pedro.lucas.blog_api.auth.DTOs.AuthResponse;
import com.pedro.lucas.blog_api.auth.DTOs.RegisterRequest;
import com.pedro.lucas.blog_api.auth.DTOs.UserResponse;
import com.pedro.lucas.blog_api.auth.Oauth.OAuthSuccessHandler;
import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.jwt.JwtAuthenticationFilter;
import com.pedro.lucas.blog_api.auth.jwt.JwtService;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenCookie;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService.IssuedRefreshToken;
import com.pedro.lucas.blog_api.ratelimit.RateLimitService;

import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.http.Cookie;

@WebMvcTest(AuthController.class)
@Import({
    WebConfig.class,
    JwtAuthenticationFilter.class,
    JwtService.class,
    RefreshTokenCookie.class,
    SecurityFilterChainTest.ProtectedEndpointConfig.class,
    SecurityFilterChainTest.OAuthClientConfig.class
})
@TestPropertySource(properties = {
    "jwt.secret=c2VjcmV0LWtleS1mb3ItdGVzdHMtMTIzNDU2Nzg5MDEyMzQ1Ng==",
    "jwt.expiration-ms=3600000",
    "jwt.refresh-expiration-ms=604800000",
    "app.auth.refresh-cookie.path=/api/v1/auth",
    "app.auth.refresh-cookie.secure=false",
    "app.auth.refresh-cookie.same-site=Lax",
    "app.auth.csrf-cookie.secure=false",
    "app.auth.csrf-cookie.same-site=Lax",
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
    private OAuthSuccessHandler oAuthSuccessHandler;

    @MockitoBean
    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        when(rateLimitService.tryConsume(anyString(), anyBoolean()))
            .thenReturn(ConsumptionProbe.consumed(1, 0));
    }

    @Test
    void protectedEndpoint_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/test/protected"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_validBearerToken_returns204() throws Exception {
        // Given
        User user = User.builder()
            .username("reader")
            .name("Reader")
            .role(Role.VISITOR)
            .build();
        String token = jwtService.generateToken(user);

        // When-Then
        mockMvc.perform(get("/api/v1/test/protected")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isNoContent());
    }

    @Test
    void csrfEndpoint_returnsTokenAndCookie() throws Exception {
        mockMvc.perform(get("/api/v1/auth/csrf"))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(cookie().exists("XSRF-TOKEN"))
            .andExpect(cookie().httpOnly("XSRF-TOKEN", true));
    }

    @Test
    void login_withoutCsrfToken_returns403() throws Exception {
        String requestJson = """
            {
                "username": "reader",
                "password": "secret"
            }
            """;

        mockMvc.perform(post("/api/v1/auth/login")
                .servletPath("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isForbidden());
    }

    @Test
    void login_withCsrfToken_returns200() throws Exception {
        when(authService.login("reader", "secret")).thenReturn(new AuthService.AuthResult(
            new AuthResponse("jwt-token", "Bearer", 3600L),
            new IssuedRefreshToken("refresh-token", 604800L)
        ));
        String requestJson = """
            {
                "username": "reader",
                "password": "secret"
            }
            """;

        CsrfHeaders csrf = obtainCsrf();
        mockMvc.perform(post("/api/v1/auth/login")
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .servletPath("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isOk());
    }

    @Test
    void register_unauthenticated_returns201() throws Exception {
        // Given
        when(authService.register(any(RegisterRequest.class)))
            .thenReturn(new UserResponse(7, "reader@example.com", "Reader", Role.VISITOR));
        String requestJson = """
            {
                "name": "Reader",
                "username": "reader@example.com",
                "password": "password123"
            }
            """;

        // When-Then
        CsrfHeaders csrf = obtainCsrf();
        mockMvc.perform(post("/api/v1/auth/register")
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .servletPath("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isCreated());
    }

    @Test
    void register_withoutCsrfToken_returns403() throws Exception {
        // Given
        String requestJson = """
            {
                "name": "Reader",
                "username": "reader@example.com",
                "password": "password123"
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/register")
                .servletPath("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isForbidden());
    }

    @Test
    void refresh_unauthenticatedWithCookie_returns200() throws Exception {
        // Given
        when(authService.refresh("refresh-token")).thenReturn(new AuthService.AuthResult(
            new AuthResponse("access-token", "Bearer", 3600L),
            new IssuedRefreshToken("new-refresh-token", 604800L)
        ));

        // When-Then
        CsrfHeaders csrf = obtainCsrf();
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .servletPath("/api/v1/auth/refresh")
                .cookie(new Cookie(RefreshTokenCookie.COOKIE_NAME, "refresh-token")))
            .andExpect(status().isOk());
    }

    @Test
    void refresh_unauthenticatedWithoutCookie_returns401() throws Exception {
        CsrfHeaders csrf = obtainCsrf();
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .servletPath("/api/v1/auth/refresh"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_unauthenticatedWithCookie_returns204AndRevokes() throws Exception {
        // When-Then
        CsrfHeaders csrf = obtainCsrf();
        mockMvc.perform(post("/api/v1/auth/logout")
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .servletPath("/api/v1/auth/logout")
                .cookie(new Cookie(RefreshTokenCookie.COOKIE_NAME, "refresh-token")))
            .andExpect(status().isNoContent());
        verify(authService).logout("refresh-token");
    }

    @Test
    void logout_unauthenticatedWithoutCookie_returns204() throws Exception {
        CsrfHeaders csrf = obtainCsrf();
        mockMvc.perform(post("/api/v1/auth/logout")
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .servletPath("/api/v1/auth/logout"))
            .andExpect(status().isNoContent());
    }

    private CsrfHeaders obtainCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
            .andExpect(status().isOk())
            .andReturn();
        String token = com.jayway.jsonpath.JsonPath.read(
            result.getResponse().getContentAsString(), "$.token");
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        return new CsrfHeaders(cookie, token);
    }

    private record CsrfHeaders(Cookie cookie, String token) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ProtectedEndpointConfig {

        @Bean
        ProtectedTestController protectedTestController() {
            return new ProtectedTestController();
        }
    }

    @RestController
    static class ProtectedTestController {

        @GetMapping("/api/v1/test/protected")
        ResponseEntity<Void> protectedEndpoint() {
            return ResponseEntity.noContent().build();
        }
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
