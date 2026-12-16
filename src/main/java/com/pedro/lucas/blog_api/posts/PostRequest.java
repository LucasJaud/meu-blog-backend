package com.pedro.lucas.blog_api.posts;

import jakarta.validation.constraints.NotBlank;

public record PostRequest(@NotBlank String title,@NotBlank String content,@NotBlank String category) {
    
}
