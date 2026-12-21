package com.pedro.lucas.blog_api.posts;

import java.time.Instant;

import com.pedro.lucas.blog_api.posts.category.Category;

public record PostDTO(Integer id, String slug, String title, String content, Category category, Instant createdAt, Instant updatedAt, Boolean draft) {
}
