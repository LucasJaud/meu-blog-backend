package com.pedro.lucas.blog_api.auth.DTOs;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
    @NotBlank(message = "nome de usuário não pode estar em branco") String username,
    @NotBlank(message = "senha não pode estar em branco")  String password) {
    
}
