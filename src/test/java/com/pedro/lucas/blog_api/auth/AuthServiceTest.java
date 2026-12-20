package com.pedro.lucas.blog_api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.pedro.lucas.blog_api.auth.DTOs.AuthResponse;
import com.pedro.lucas.blog_api.auth.DTOs.RegisterRequest;
import com.pedro.lucas.blog_api.auth.DTOs.UserResponse;
import com.pedro.lucas.blog_api.auth.jwt.JwtService;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService;
import com.pedro.lucas.blog_api.err.InvalidUsernameOrPasswordException;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService.IssuedRefreshToken;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService.Rotation;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    @Test
    void register_validRequest_savesVisitorWithEncodedPasswordAndReturnsResponse() {
        // Given
        RegisterRequest request = new RegisterRequest("Reader", "reader", "password123");
        User savedUser = User.builder()
            .id(7)
            .username("reader")
            .name("Reader")
            .password("encoded-password")
            .role(Role.VISITOR)
            .build();
        when(userRepository.existsByUsername("reader")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        // When
        UserResponse actualResponse = authService.register(request);

        // Then
        assertThat(actualResponse).isEqualTo(new UserResponse(7, "reader", "Reader", Role.VISITOR));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User actualUser = userCaptor.getValue();
        assertThat(actualUser.getUsername()).isEqualTo("reader");
        assertThat(actualUser.getName()).isEqualTo("Reader");
        assertThat(actualUser.getPassword()).isEqualTo("encoded-password");
        assertThat(actualUser.getRole()).isEqualTo(Role.VISITOR);
    }

    @Test
    void register_existingUsername_throwsConflict() {
        // Given
        RegisterRequest request = new RegisterRequest("Reader", "reader", "password123");
        when(userRepository.existsByUsername("reader")).thenReturn(true);

        // When
        ResponseStatusException actualException = assertThrows(
            ResponseStatusException.class,
            () -> authService.register(request)
        );

        // Then
        assertThat(actualException.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(actualException.getReason()).isEqualTo("Nome de usuário já cadastrado");
        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void login_validCredentials_returnsBearerToken() {
        // Given
        User user = User.builder()
            .username("reader")
            .name("Reader")
            .role(Role.VISITOR)
            .build();
        Authentication authenticated = UsernamePasswordAuthenticationToken.authenticated(
            user,
            null,
            user.getAuthorities()
        );
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticated);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);
        when(refreshTokenService.issue(user)).thenReturn(new IssuedRefreshToken("refresh-token", 604800L));

        // When
        AuthService.AuthResult actualResult = authService.login("reader", "secret");

        // Then
        assertThat(actualResult.response())
            .isEqualTo(new AuthResponse("jwt-token", "Bearer", 3600L));
        assertThat(actualResult.refreshToken())
            .isEqualTo(new IssuedRefreshToken("refresh-token", 604800L));

        ArgumentCaptor<Authentication> authenticationCaptor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(authenticationCaptor.capture());
        assertThat(authenticationCaptor.getValue().getPrincipal()).isEqualTo("reader");
        assertThat(authenticationCaptor.getValue().getCredentials()).isEqualTo("secret");
        verify(jwtService).generateToken(user);
        verify(refreshTokenService).issue(user);
    }

    @Test
    void login_badCredentials_throwsInvalidUsernameOrPassword() {
        // Given
        when(authenticationManager.authenticate(any(Authentication.class)))
            .thenThrow(new BadCredentialsException("Bad credentials"));

        // When-Then
        assertThatThrownBy(() -> authService.login("reader", "wrong"))
            .isInstanceOf(InvalidUsernameOrPasswordException.class)
            .hasMessage("E-mail ou senha inválidos!");
        verifyNoInteractions(jwtService);
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void refresh_validToken_returnsNewAccessAndRefreshTokens() {
        // Given
        User user = User.builder()
            .username("reader")
            .name("Reader")
            .role(Role.VISITOR)
            .build();
        Rotation rotation = new Rotation(user, new IssuedRefreshToken("new-refresh-token", 604800L));
        when(refreshTokenService.rotate("old-refresh-token")).thenReturn(rotation);
        when(jwtService.generateToken(user)).thenReturn("new-jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        // When
        AuthService.AuthResult actualResult = authService.refresh("old-refresh-token");

        // Then
        assertThat(actualResult.response())
            .isEqualTo(new AuthResponse("new-jwt-token", "Bearer", 3600L));
        assertThat(actualResult.refreshToken())
            .isEqualTo(new IssuedRefreshToken("new-refresh-token", 604800L));
        verify(refreshTokenService).rotate("old-refresh-token");
        verify(jwtService).generateToken(user);
    }

    @Test
    void logout_revokesRefreshToken() {
        // When
        authService.logout("refresh-token");

        // Then
        verify(refreshTokenService).revoke("refresh-token");
    }
}
