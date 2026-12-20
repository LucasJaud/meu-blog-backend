package com.pedro.lucas.blog_api.config;

import com.pedro.lucas.blog_api.ratelimit.RateLimitFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfig {

    @Bean
    FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(RateLimitFilter filter){
        FilterRegistrationBean<RateLimitFilter>  registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return  registration;
    }
}
