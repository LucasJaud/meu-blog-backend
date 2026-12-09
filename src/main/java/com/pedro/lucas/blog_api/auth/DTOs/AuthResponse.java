package com.pedro.lucas.blog_api.auth.DTOs;

public record AuthResponse(
    String accessToken,
    String tokenType,
    long expiresInSeconds,
    String refreshToken,
    long refreshExpiresInSeconds
) {
}
