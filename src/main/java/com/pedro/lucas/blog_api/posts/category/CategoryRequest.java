package com.pedro.lucas.blog_api.posts.category;

import jakarta.validation.constraints.NotBlank;

public record CategoryRequest(@NotBlank String category) {
    
}
