package com.pedro.lucas.blog_api.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import com.pedro.lucas.blog_api.auth.jwt.JwtService;

import io.jsonwebtoken.JwtException;

class JwtServiceTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(
        "a sufficiently long secret key for jwt tests".getBytes(StandardCharsets.UTF_8)
    );

    @Test
    void generatesAndReadsTokenForUser() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        User user = User.builder().username("reader").role(Role.VISITOR).build();

        String token = jwtService.generateToken(user);
        JwtService.JwtIdentity identity = jwtService.extractIdentity(token);

        assertEquals("reader", identity.username());
        assertEquals(Role.VISITOR, identity.role());
        assertEquals(60, jwtService.getExpirationSeconds());
    }

    @Test
    void rejectsExpiredToken() throws InterruptedException {
        JwtService jwtService = new JwtService(SECRET, 1);
        User user = User.builder().username("reader").role(Role.VISITOR).build();
        String token = jwtService.generateToken(user);
        Thread.sleep(10);

        assertThrows(JwtException.class, () -> jwtService.extractIdentity(token));
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() {
        User user = User.builder().username("reader").role(Role.VISITOR).build();
        String token = new JwtService(SECRET, 60_000).generateToken(user);
        String otherSecret = Base64.getEncoder().encodeToString(
            "a different sufficiently long key for jwt tests".getBytes(StandardCharsets.UTF_8)
        );

        assertThrows(JwtException.class, () -> new JwtService(otherSecret, 60_000).extractIdentity(token));
    }
}
