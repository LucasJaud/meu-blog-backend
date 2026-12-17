package com.pedro.lucas.blog_api.posts;

import jakarta.validation.constraints.NotBlank;

public record PostRequest(
    @NotBlank(message = "titulo do post nao pode estar nullo ou vazio") String title,
    @NotBlank(message = "corpo do post nao pode estar nullo ou vazio") String content,
    @NotBlank(message = "categoria do post nao pode estar nullo ou vazio") String category) {
    
}
