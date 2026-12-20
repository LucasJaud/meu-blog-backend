package com.pedro.lucas.blog_api.auth.DTOs;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank @Size(max = 60) String name,
    @NotBlank
    @Email(message = "Informe um e-mail válido")
    @Pattern(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Informe um e-mail válido")
    @Size(max = 155) String username,
    @NotBlank @Size(min = 8, max = 72) String password
){
    
}
