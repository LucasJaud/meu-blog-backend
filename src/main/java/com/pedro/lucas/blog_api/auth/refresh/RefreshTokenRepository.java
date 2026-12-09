package com.pedro.lucas.blog_api.auth.refresh;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pedro.lucas.blog_api.auth.User;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
        update RefreshToken token
           set token.revokedAt = :revokedAt
         where token.user = :user
           and token.revokedAt is null
        """)
    int revokeAllActiveByUser(@Param("user") User user, @Param("revokedAt") Instant revokedAt);
}
