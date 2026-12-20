package com.pedro.lucas.blog_api.auth.refresh;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pedro.lucas.blog_api.auth.User;

@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;
    private final long expirationMillis;
    private final long graceMillis;
    private final SecureRandom secureRandom;
    private final Clock clock;

    public RefreshTokenService(
        RefreshTokenRepository repository,
        @Value("${jwt.refresh-expiration-ms:604800000}") long expirationMillis,
        @Value("${app.auth.refresh-grace-ms:20000}") long graceMillis
    ) {
        if (expirationMillis <= 0) {
            throw new IllegalArgumentException("A expiração do refresh token deve ser maior que zero");
        }
        if (graceMillis < 0) {
            throw new IllegalArgumentException("O período de tolerância do refresh token não pode ser negativo");
        }
        this.repository = repository;
        this.expirationMillis = expirationMillis;
        this.graceMillis = graceMillis;
        this.secureRandom = new SecureRandom();
        this.clock = Clock.systemUTC();
    }

    @Transactional
    public IssuedRefreshToken issue(User user) {
        Instant now = clock.instant();
        String rawToken = generateRawToken();

        RefreshToken token = RefreshToken.builder()
            .tokenHash(hash(rawToken))
            .user(user)
            .createdAt(now)
            .expiresAt(now.plusMillis(expirationMillis))
            .build();
        repository.save(token);

        return new IssuedRefreshToken(rawToken, getExpirationSeconds());
    }

    /**
     * Validates and rotates a refresh token. A successful rotation revokes the
     * presented token and issues a brand new one. Reusing a token revoked inside
     * the grace window (concurrent tabs) is rejected without side effects; reuse
     * after the window is treated as theft and revokes every active token for
     * that user.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public Rotation rotate(String rawToken) {
        Instant now = clock.instant();

        RefreshToken stored = repository.findByTokenHashForUpdate(hash(rawToken))
            .orElseThrow(this::invalidToken);

        if (stored.isRevoked()) {
            // Concurrent tabs may race while rotating. A recently revoked token is
            // treated as a benign retry within the grace window: reject it without
            // killing every session. Reuse after the window is treated as theft.
            if (!isWithinGracePeriod(stored.getRevokedAt(), now)) {
                repository.revokeAllActiveByUser(stored.getUser(), now);
            }
            throw invalidToken();
        }

        if (stored.isExpired(now)) {
            stored.setRevokedAt(now);
            repository.save(stored);
            throw invalidToken();
        }

        stored.setRevokedAt(now);
        repository.save(stored);

        IssuedRefreshToken issued = issue(stored.getUser());
        return new Rotation(stored.getUser(), issued);
    }

    /**
     * Revokes the given refresh token. Idempotent: unknown or already revoked
     * tokens are ignored so that logout never leaks whether a token exists.
     */
    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(hash(rawToken)).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.setRevokedAt(clock.instant());
                repository.save(token);
            }
        });
    }

    public long getExpirationSeconds() {
        return expirationMillis / 1000;
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível", exception);
        }
    }

    private boolean isWithinGracePeriod(Instant revokedAt, Instant now) {
        if (revokedAt == null) {
            return false;
        }
        return !now.isAfter(revokedAt.plusMillis(graceMillis));
    }

    private ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido");
    }

    public record IssuedRefreshToken(String token, long expiresInSeconds) {
    }

    public record Rotation(User user, IssuedRefreshToken refreshToken) {
    }
}
