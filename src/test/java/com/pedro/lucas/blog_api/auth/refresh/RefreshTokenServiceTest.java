package com.pedro.lucas.blog_api.auth.refresh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService.IssuedRefreshToken;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService.Rotation;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository repository;

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(repository, 60_000, 20_000);
    }

    @Test
    void issue_savesHashedTokenAndReturnsRawToken() {
        // Given
        User user = newUser();
        when(repository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        IssuedRefreshToken issued = service.issue(user);

        // Then
        assertThat(issued.token()).isNotBlank();
        assertThat(issued.expiresInSeconds()).isEqualTo(60);

        var captor = org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        RefreshToken stored = captor.getValue();
        assertThat(stored.getTokenHash()).hasSize(64).isNotEqualTo(issued.token());
        assertThat(stored.getTokenHash()).isEqualTo(RefreshTokenService.hash(issued.token()));
        assertThat(stored.getUser()).isSameAs(user);
        assertThat(stored.isRevoked()).isFalse();
        assertThat(stored.getExpiresAt()).isAfter(stored.getCreatedAt());
    }

    @Test
    void rotate_validToken_revokesOldTokenAndIssuesNewOne() {
        // Given
        User user = newUser();
        String rawToken = "valid-refresh-token";
        RefreshToken stored = storedToken(user, rawToken, Instant.now().plusSeconds(60));
        when(repository.findByTokenHashForUpdate(RefreshTokenService.hash(rawToken)))
            .thenReturn(Optional.of(stored));
        when(repository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        Rotation rotation = service.rotate(rawToken);

        // Then
        assertThat(stored.isRevoked()).isTrue();
        assertThat(rotation.user()).isSameAs(user);
        assertThat(rotation.refreshToken().token()).isNotBlank().isNotEqualTo(rawToken);
        verify(repository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    void rotate_recentlyRevokedToken_throwsUnauthorizedWithoutRevokingOtherSessions() {
        // Given
        User user = newUser();
        String rawToken = "reused-refresh-token";
        RefreshToken stored = storedToken(user, rawToken, Instant.now().plusSeconds(60));
        stored.setRevokedAt(Instant.now());
        when(repository.findByTokenHashForUpdate(RefreshTokenService.hash(rawToken)))
            .thenReturn(Optional.of(stored));

        // When-Then
        assertThatThrownBy(() -> service.rotate(rawToken))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(repository, never()).revokeAllActiveByUser(any(User.class), any(Instant.class));
        verify(repository, never()).save(any(RefreshToken.class));
    }

    @Test
    void rotate_revokedTokenOutsideGraceWindow_revokesEveryActiveTokenAndThrowsUnauthorized() {
        // Given
        User user = newUser();
        String rawToken = "stolen-refresh-token";
        RefreshToken stored = storedToken(user, rawToken, Instant.now().plusSeconds(60));
        stored.setRevokedAt(Instant.now().minusSeconds(120));
        when(repository.findByTokenHashForUpdate(RefreshTokenService.hash(rawToken)))
            .thenReturn(Optional.of(stored));

        // When-Then
        assertThatThrownBy(() -> service.rotate(rawToken))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(repository).revokeAllActiveByUser(eq(user), any(Instant.class));
        verify(repository, never()).save(any(RefreshToken.class));
    }

    @Test
    void rotate_expiredToken_revokesTokenAndThrowsUnauthorized() {
        // Given
        User user = newUser();
        String rawToken = "expired-refresh-token";
        RefreshToken stored = storedToken(user, rawToken, Instant.now().minusSeconds(1));
        when(repository.findByTokenHashForUpdate(RefreshTokenService.hash(rawToken)))
            .thenReturn(Optional.of(stored));
        when(repository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When-Then
        assertThatThrownBy(() -> service.rotate(rawToken))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThat(stored.isRevoked()).isTrue();
        verify(repository).save(stored);
    }

    @Test
    void rotate_unknownToken_throwsUnauthorizedWithoutSaving() {
        // Given
        when(repository.findByTokenHashForUpdate(RefreshTokenService.hash("unknown-token")))
            .thenReturn(Optional.empty());

        // When-Then
        assertThatThrownBy(() -> service.rotate("unknown-token"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(repository, never()).save(any(RefreshToken.class));
        verify(repository, never()).revokeAllActiveByUser(any(User.class), any(Instant.class));
    }

    @Test
    void revoke_activeToken_marksItAsRevoked() {
        // Given
        User user = newUser();
        String rawToken = "active-refresh-token";
        RefreshToken stored = storedToken(user, rawToken, Instant.now().plusSeconds(60));
        when(repository.findByTokenHash(RefreshTokenService.hash(rawToken)))
            .thenReturn(Optional.of(stored));
        when(repository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        service.revoke(rawToken);

        // Then
        assertThat(stored.isRevoked()).isTrue();
        verify(repository).save(stored);
    }

    @Test
    void revoke_unknownToken_doesNothing() {
        // Given
        when(repository.findByTokenHash(RefreshTokenService.hash("unknown-token")))
            .thenReturn(Optional.empty());

        // When
        service.revoke("unknown-token");

        // Then
        verify(repository, never()).save(any(RefreshToken.class));
    }

    @Test
    void revoke_alreadyRevokedToken_doesNotSaveAgain() {
        // Given
        User user = newUser();
        String rawToken = "already-revoked-token";
        RefreshToken stored = storedToken(user, rawToken, Instant.now().plusSeconds(60));
        stored.setRevokedAt(Instant.now().minusSeconds(10));
        when(repository.findByTokenHash(RefreshTokenService.hash(rawToken)))
            .thenReturn(Optional.of(stored));

        // When
        service.revoke(rawToken);

        // Then
        verify(repository, never()).save(any(RefreshToken.class));
    }

    private RefreshToken storedToken(User user, String rawToken, Instant expiresAt) {
        return RefreshToken.builder()
            .tokenHash(RefreshTokenService.hash(rawToken))
            .user(user)
            .createdAt(Instant.now().minusSeconds(60))
            .expiresAt(expiresAt)
            .build();
    }

    private User newUser() {
        return User.builder()
            .id(1)
            .username("reader")
            .name("Reader")
            .role(Role.VISITOR)
            .build();
    }
}
