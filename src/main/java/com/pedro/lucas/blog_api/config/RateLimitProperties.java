package com.pedro.lucas.blog_api.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.ratelimit")
public record RateLimitProperties(
        @Valid Policy auth,
        @Valid Policy application
    ) {
        public record Policy(
                @Min(1) long capacity,
                @Min(1) long durationRefill
        ){}
}
