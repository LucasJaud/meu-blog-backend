package com.pedro.lucas.blog_api.auth.jwt;

import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMillis;

    public JwtService(
        @Value("${jwt.secret}") String base64Secret,
        @Value("${jwt.expiration-ms:3600000}") long expirationMillis
    ) {
        this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        if (expirationMillis <= 0) {
            throw new IllegalArgumentException("A expiração do JWT deve ser maior que zero");
        }
        this.expirationMillis = expirationMillis;
    }

    public String generateToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
            .subject(user.getUsername())
            .claim("role", user.getRole().name())
            .claim("name", user.getName())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusMillis(expirationMillis)))
            .signWith(signingKey)
            .compact();
    }

    public JwtIdentity extractIdentity(String token) {
        Claims claims = parseClaims(token);
        String username = claims.getSubject();
        String roleName = claims.get("role", String.class);
        if (username == null || roleName == null) {
            throw new JwtException("O JWT está sem as claims obrigatórias");
        }
        return new JwtIdentity(username, Role.valueOf(roleName));
    }

    public long getExpirationSeconds() {
        return expirationMillis / 1000;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
            .verifyWith(signingKey)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    public record JwtIdentity(String username, Role role) {
    }
}
