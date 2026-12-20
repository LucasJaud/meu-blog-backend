package com.pedro.lucas.blog_api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

import com.pedro.lucas.blog_api.auth.DTOs.AuthResponse;
import com.pedro.lucas.blog_api.auth.DTOs.RegisterRequest;
import com.pedro.lucas.blog_api.auth.DTOs.UserResponse;
import com.pedro.lucas.blog_api.auth.jwt.JwtService;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenCookie;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService.IssuedRefreshToken;
import com.pedro.lucas.blog_api.err.InvalidUsernameOrPasswordException;
import com.pedro.lucas.blog_api.ratelimit.RateLimitService;

import jakarta.servlet.http.Cookie;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(RefreshTokenCookie.class)
@TestPropertySource(properties = {
    "jwt.refresh-expiration-ms=604800000",
    "app.auth.refresh-cookie.path=/api/v1/auth",
    "app.auth.refresh-cookie.secure=false",
    "app.auth.refresh-cookie.same-site=Lax"
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private RateLimitService rateLimitService;

    @Test
    void register_validRequest_returns201WithUserJson() throws Exception {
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
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(7))
            .andExpect(jsonPath("$.username").value("reader@example.com"))
            .andExpect(jsonPath("$.name").value("Reader"))
            .andExpect(jsonPath("$.role").value("VISITOR"));
    }

    @Test
    void register_usernameNotEmail_returns400() throws Exception {
        // Given
        String requestJson = """
            {
                "name": "Reader",
                "username": "reader",
                "password": "password123"
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isBadRequest())
            .andExpect(result -> {
                MethodArgumentNotValidException actualException =
                    (MethodArgumentNotValidException) result.getResolvedException();
                assertThat(actualException).isNotNull();
                assertThat(actualException.getBindingResult().getFieldError("username").getDefaultMessage())
                    .isEqualTo("Informe um e-mail válido");
            });
    }

    @Test
    void register_passwordTooShort_returns400() throws Exception {
        // Given
        String requestJson = """
            {
                "name": "Reader",
                "username": "reader@example.com",
                "password": "1234567"
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isBadRequest())
            .andExpect(result -> {
                MethodArgumentNotValidException actualException =
                    (MethodArgumentNotValidException) result.getResolvedException();
                assertThat(actualException).isNotNull();
                assertThat(actualException.getBindingResult().getFieldError("password").getCode())
                    .isEqualTo("Size");
            });
    }

    @Test
    void register_existingUsername_returns409() throws Exception {
        // Given
        when(authService.register(any(RegisterRequest.class)))
            .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Nome de usuário já cadastrado"));
        String requestJson = """
            {
                "name": "Reader",
                "username": "reader@example.com",
                "password": "password123"
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isConflict());
    }

    @Test
    void login_validRequest_returns200WithAccessTokenAndRefreshCookie() throws Exception {
        // Given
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

        // When-Then
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                containsString("refresh_token=refresh-token"),
                containsString("HttpOnly"),
                containsString("Path=/api/v1/auth"),
                containsString("Max-Age=604800"),
                containsString("SameSite=Lax")
            )))
            .andExpect(jsonPath("$.accessToken").value("jwt-token"))
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresInSeconds").value(3600))
            .andExpect(jsonPath("$.refreshToken").doesNotExist())
            .andExpect(jsonPath("$.refreshExpiresInSeconds").doesNotExist());
    }

    @Test
    void login_blankPassword_returns400() throws Exception {
        // Given
        String requestJson = """
            {
                "username": "reader",
                "password": ""
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isBadRequest())
            .andExpect(result -> {
                MethodArgumentNotValidException actualException =
                    (MethodArgumentNotValidException) result.getResolvedException();
                assertThat(actualException).isNotNull();
                assertThat(actualException.getBindingResult().getFieldError("password").getCode())
                    .isEqualTo("NotBlank");
            });
    }

    @Test
    void login_badCredentials_returns401() throws Exception {
        // Given
        when(authService.login("reader", "wrong"))
            .thenThrow(new InvalidUsernameOrPasswordException("E-mail ou senha inválidos!"));
        String requestJson = """
            {
                "username": "reader",
                "password": "wrong"
            }
            """;

        // When-Then
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.msg").value("E-mail ou senha inválidos!"));
    }

    @Test
    void refresh_validCookie_returns200WithRotatedCookie() throws Exception {
        // Given
        when(authService.refresh("old-refresh-token")).thenReturn(new AuthService.AuthResult(
            new AuthResponse("new-jwt-token", "Bearer", 3600L),
            new IssuedRefreshToken("new-refresh-token", 604800L)
        ));

        // When-Then
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(new Cookie(RefreshTokenCookie.COOKIE_NAME, "old-refresh-token")))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                containsString("refresh_token=new-refresh-token"),
                containsString("HttpOnly"),
                containsString("Path=/api/v1/auth")
            )))
            .andExpect(jsonPath("$.accessToken").value("new-jwt-token"))
            .andExpect(jsonPath("$.refreshToken").doesNotExist());
    }

    @Test
    void refresh_withoutCookie_returns401AndDoesNotCallService() throws Exception {
        // When-Then
        mockMvc.perform(post("/api/v1/auth/refresh"))
            .andExpect(status().isUnauthorized());
        verify(authService, never()).refresh(anyString());
    }

    @Test
    void refresh_invalidCookie_returns401() throws Exception {
        // Given
        when(authService.refresh("invalid-token"))
            .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido"));

        // When-Then
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(new Cookie(RefreshTokenCookie.COOKIE_NAME, "invalid-token")))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_withCookie_returns204AndClearsCookie() throws Exception {
        // When-Then
        mockMvc.perform(post("/api/v1/auth/logout")
                .cookie(new Cookie(RefreshTokenCookie.COOKIE_NAME, "refresh-token")))
            .andExpect(status().isNoContent())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                containsString("refresh_token="),
                containsString("Max-Age=0"),
                containsString("Path=/api/v1/auth")
            )));
        verify(authService).logout("refresh-token");
    }

    @Test
    void logout_withoutCookie_returns204WithoutCallingService() throws Exception {
        // When-Then
        mockMvc.perform(post("/api/v1/auth/logout"))
            .andExpect(status().isNoContent());
        verify(authService, never()).logout(anyString());
    }
}
