package com.pedro.lucas.blog_api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.owner")
public record OwnerProperties(boolean enabled, String username, String password, String name) {
}
