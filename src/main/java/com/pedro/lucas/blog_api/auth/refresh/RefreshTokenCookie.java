package com.pedro.lucas.blog_api.auth.refresh;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenCookie {

    public static final String COOKIE_NAME = "refresh_token";

    private final String path;
    private final boolean secure;
    private final String sameSite;
    private final Duration maxAge;

    public RefreshTokenCookie(
        @Value("${app.auth.refresh-cookie.path:/api/v1/auth}") String path,
        @Value("${app.auth.refresh-cookie.secure:true}") boolean secure,
        @Value("${app.auth.refresh-cookie.same-site:Lax}") String sameSite,
        @Value("${jwt.refresh-expiration-ms:604800000}") long expirationMillis
    ) {
        if (expirationMillis <= 0) {
            throw new IllegalArgumentException("A expiração do refresh token deve ser maior que zero");
        }
        if ("None".equalsIgnoreCase(sameSite) && !secure) {
            throw new IllegalArgumentException("SameSite=None exige um cookie de refresh seguro");
        }
        this.path = path;
        this.secure = secure;
        this.sameSite = sameSite;
        this.maxAge = Duration.ofSeconds(expirationMillis / 1000);
    }

    public ResponseCookie create(String rawToken) {
        return base(rawToken)
            .maxAge(maxAge)
            .build();
    }

    public ResponseCookie clear() {
        return base("")
            .maxAge(Duration.ZERO)
            .build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(COOKIE_NAME, value)
            .httpOnly(true)
            .secure(secure)
            .path(path)
            .sameSite(sameSite);
    }
}
