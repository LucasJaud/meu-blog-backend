package com.pedro.lucas.blog_api.posts;

public record PostFilterRequest(
    String tag,
    String category,
    String postType) {
}
