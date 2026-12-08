package com.pedro.lucas.blog_api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

import com.pedro.lucas.blog_api.auth.DTOs.AuthResponse;
import com.pedro.lucas.blog_api.auth.DTOs.RegisterRequest;
import com.pedro.lucas.blog_api.auth.DTOs.UserResponse;
import com.pedro.lucas.blog_api.auth.jwt.JwtService;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void register_validRequest_returns201WithUserJson() throws Exception {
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
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(7))
            .andExpect(jsonPath("$.email").value("reader"))
            .andExpect(jsonPath("$.name").value("Reader"))
            .andExpect(jsonPath("$.role").value("VISITOR"));
    }

    @Test
    void register_passwordTooShort_returns400() throws Exception {
        // Given
        String requestJson = """
            {
                "name": "Reader",
                "username": "reader",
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
            .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Username is already registered"));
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
            .andExpect(status().isConflict());
    }

    @Test
    void login_validRequest_returns200WithAuthResponse() throws Exception {
        // Given
        when(authService.login("reader", "secret"))
            .thenReturn(new AuthResponse("jwt-token", "Bearer", 3600L));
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
            .andExpect(jsonPath("$.accessToken").value("jwt-token"))
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresInSeconds").value(3600));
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
            .thenThrow(new BadCredentialsException("Bad credentials"));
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
            .andExpect(status().isUnauthorized());
    }
}
