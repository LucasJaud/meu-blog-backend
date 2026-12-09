package com.pedro.lucas.blog_api.auth.DTOs;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(
    @NotBlank(message = "refreshToken cannot be blank") String refreshToken
) {
}
