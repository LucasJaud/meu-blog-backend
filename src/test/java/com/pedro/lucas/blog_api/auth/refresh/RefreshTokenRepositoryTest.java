package com.pedro.lucas.blog_api.auth.refresh;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.support.PostgresTestContainer;

import jakarta.persistence.EntityManager;

@DataJpaTest(properties = "spring.jpa.show-sql=false")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
class RefreshTokenRepositoryTest {

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        PostgresTestContainer.registerDatasource(registry);
    }

    @Test
    void findByTokenHash_existingToken_returnsToken() {
        // Given
        User user = persistUser("reader@test.com");
        persistToken(user, "hash-1", null);

        // When
        var actualToken = refreshTokenRepository.findByTokenHash("hash-1");

        // Then
        assertThat(actualToken).isPresent();
        assertThat(actualToken.get().getUser().getId()).isEqualTo(user.getId());
        assertThat(actualToken.get().isRevoked()).isFalse();
    }

    @Test
    void findByTokenHash_unknownToken_returnsEmpty() {
        // Given
        User user = persistUser("reader@test.com");
        persistToken(user, "hash-1", null);

        // When
        var actualToken = refreshTokenRepository.findByTokenHash("missing");

        // Then
        assertThat(actualToken).isEmpty();
    }

    @Test
    void revokeAllActiveByUser_revokesOnlyActiveTokens() {
        // Given
        User user = persistUser("reader@test.com");
        RefreshToken active = persistToken(user, "active-hash", null);
        RefreshToken alreadyRevoked = persistToken(user, "revoked-hash", Instant.now().minusSeconds(60));
        entityManager.flush();

        // When
        int updated = refreshTokenRepository.revokeAllActiveByUser(user, Instant.now());
        entityManager.clear();

        // Then
        assertThat(updated).isEqualTo(1);
        assertThat(refreshTokenRepository.findById(active.getId()).orElseThrow().isRevoked()).isTrue();
        assertThat(refreshTokenRepository.findById(alreadyRevoked.getId()).orElseThrow().isRevoked()).isTrue();
    }

    private User persistUser(String username) {
        return userRepository.save(User.builder()
            .username(username)
            .name("Reader")
            .role(Role.VISITOR)
            .build());
    }

    private RefreshToken persistToken(User user, String hash, Instant revokedAt) {
        return refreshTokenRepository.save(RefreshToken.builder()
            .tokenHash(hash)
            .user(user)
            .createdAt(Instant.now().minusSeconds(60))
            .expiresAt(Instant.now().plusSeconds(3600))
            .revokedAt(revokedAt)
            .build());
    }
}
