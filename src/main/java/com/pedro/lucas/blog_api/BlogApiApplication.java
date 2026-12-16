package com.pedro.lucas.blog_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

import com.pedro.lucas.blog_api.config.OwnerProperties;

@SpringBootApplication
@EnableWebSecurity
@EnableConfigurationProperties(OwnerProperties.class)
public class BlogApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(BlogApiApplication.class, args);
	}

}
