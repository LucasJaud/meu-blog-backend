package com.pedro.lucas.blog_api.posts;

import jakarta.validation.constraints.NotBlank;

public record PostRequest(
    @NotBlank(message = "título do post não pode estar nulo ou vazio") String title,
    @NotBlank(message = "corpo do post não pode estar nulo ou vazio") String content,
    @NotBlank(message = "categoria do post não pode estar nulo ou vazio") String category,
    Boolean draft
    )
{
    
}
