package com.pedro.lucas.blog_api.auth.Oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.util.ReflectionTestUtils;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.jwt.JwtService;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenCookie;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService.IssuedRefreshToken;
import com.pedro.lucas.blog_api.err.InvalidOAuthEmailException;
import com.pedro.lucas.blog_api.err.UsernameAlreadyExistsException;

@ExtendWith(MockitoExtension.class)
class OAuthSuccessHandlerTest {

    private static final String FRONT_URL = "http://localhost:4200";

    @Mock
    private OAuthUserService oAuthUserService;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private RefreshTokenCookie refreshTokenCookie;

    @Mock
    private OidcUser oidcUser;

    @InjectMocks
    private OAuthSuccessHandler handler;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(handler, "frontUrl", FRONT_URL);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void onAuthenticationSuccess_success_redirectsWithTokenInFragment() throws Exception {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockHttpSession session = (MockHttpSession) request.getSession();
        User user = User.builder()
            .username("reader@test.com")
            .role(Role.VISITOR)
            .build();
        when(oAuthUserService.findOrCreate("google", oidcUser)).thenReturn(user);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");
        when(refreshTokenService.issue(user))
            .thenReturn(new IssuedRefreshToken("refresh-token", 604800L));
        when(refreshTokenCookie.create("refresh-token")).thenReturn(
            ResponseCookie.from("refresh_token", "refresh-token")
                .httpOnly(true)
                .path("/api/v1/auth")
                .maxAge(604800)
                .sameSite("Lax")
                .build()
        );
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated("previous-user", null, List.of())
        );

        // When
        handler.onAuthenticationSuccess(request, response, authentication());

        // Then
        assertThat(response.getRedirectedUrl())
            .isEqualTo("http://localhost:4200/oauth/callback#token=jwt-token");
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE))
            .anyMatch(header -> header.contains("refresh_token=refresh-token")
                && header.contains("HttpOnly"))
            .anyMatch(header -> header.contains("JSESSIONID=")
                && header.contains("Max-Age=0"));
        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void onAuthenticationSuccess_usernameAlreadyExists_redirectsWithUsernameError() throws Exception {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(oAuthUserService.findOrCreate("google", oidcUser))
            .thenThrow(new UsernameAlreadyExistsException("reader@test.com"));

        // When
        handler.onAuthenticationSuccess(request, response, authentication());

        // Then
        assertThat(response.getRedirectedUrl())
            .isEqualTo("http://localhost:4200/oauth/callback?error=username_already_exists");
    }

    @Test
    void onAuthenticationSuccess_invalidEmail_redirectsWithInvalidEmailError() throws Exception {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(oAuthUserService.findOrCreate("google", oidcUser))
            .thenThrow(new InvalidOAuthEmailException("O provedor OAuth não retornou um e-mail verificado"));

        // When
        handler.onAuthenticationSuccess(request, response, authentication());

        // Then
        assertThat(response.getRedirectedUrl())
            .isEqualTo("http://localhost:4200/oauth/callback?error=invalid_email");
    }

    @Test
    void onAuthenticationSuccess_unexpectedError_redirectsWithOauthFailedError() throws Exception {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(oAuthUserService.findOrCreate("google", oidcUser))
            .thenThrow(new IllegalStateException("boom"));

        // When
        handler.onAuthenticationSuccess(request, response, authentication());

        // Then
        assertThat(response.getRedirectedUrl())
            .isEqualTo("http://localhost:4200/oauth/callback?error=oauth_failed");
    }

    private OAuth2AuthenticationToken authentication() {
        return new OAuth2AuthenticationToken(
            oidcUser,
            List.of(new SimpleGrantedAuthority("VISITOR")),
            "google"
        );
    }
}
