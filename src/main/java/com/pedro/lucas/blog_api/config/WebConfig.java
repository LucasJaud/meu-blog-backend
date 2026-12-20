package com.pedro.lucas.blog_api.config;

import com.pedro.lucas.blog_api.auth.Oauth.OAuthSuccessHandler;
import java.util.List;

import com.pedro.lucas.blog_api.ratelimit.RateLimitFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.pedro.lucas.blog_api.auth.jwt.JwtAuthenticationFilter;

@Configuration 
@EnableWebSecurity 
public class WebConfig {

    private static final Logger logger = LoggerFactory.getLogger(WebConfig.class);

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final OAuthSuccessHandler oAuthSuccessHandler;
    private final RateLimitFilter rateLimitFilter;

    public WebConfig(JwtAuthenticationFilter jwtAuthenticationFilter, OAuthSuccessHandler oAuthSuccessHandler, RateLimitFilter rateLimitFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.oAuthSuccessHandler = oAuthSuccessHandler;
        this.rateLimitFilter = rateLimitFilter;
    }

    @Value("${front.url}") 
    private String frontUrl;

    @Value("${app.auth.csrf-cookie.secure:true}")
    private boolean csrfCookieSecure;

    @Value("${app.auth.csrf-cookie.same-site:Lax}")
    private String csrfCookieSameSite;

    @Value("${app.auth.csrf-cookie.http-only:true}")
    private boolean csrfCookieHttpOnly;

    @Value("${app.auth.csrf-enabled}")
    private boolean csrfEnabled;
    
    @Bean 
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        if (csrfEnabled) {
            CookieCsrfTokenRepository csrfTokenRepository = new CookieCsrfTokenRepository();
            csrfTokenRepository.setCookieCustomizer(cookie -> cookie
                .httpOnly(csrfCookieHttpOnly)
                .secure(csrfCookieSecure)
                .sameSite(csrfCookieSameSite));

            http.csrf(csrf -> csrf
                .csrfTokenRepository(csrfTokenRepository)
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                .ignoringRequestMatchers(this::isJwtRequest)
            );
        } else {
            http.csrf(csrf -> csrf.disable());
        }

        http
            .cors(Customizer.withDefaults())
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers(
                    "/api/v1/auth/csrf",
                    "/api/v1/auth/register",
                    "/api/v1/auth/login",
                    "/api/v1/auth/refresh",
                    "/api/v1/auth/logout",
                    "/oauth2/**",
                    "/login/oauth2/**",
                    "/actuator/health",
                    "/error"
                ).permitAll();
                
                auth.requestMatchers(HttpMethod.POST,"/api/v1/posts/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.PUT,"/api/v1/posts/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.DELETE,"/api/v1/posts/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.GET,"/api/v1/posts/**").permitAll();
                auth.requestMatchers(HttpMethod.POST,"/api/v1/category/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.PUT,"/api/v1/category/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.DELETE,"/api/v1/category/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.GET,"/api/v1/category/**").permitAll();
                auth.anyRequest().authenticated();
            })
            .oauth2Login(oauth2 -> oauth2
                .successHandler(oAuthSuccessHandler)
                .failureUrl(frontUrl + "/oauth/failure?reason=oauth_failed")
            )
            .exceptionHandling(exception -> exception
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    logger.warn(
                        "Acesso negado para {} {} de {}: {} - {}",
                        request.getMethod(),
                        request.getRequestURI(),
                        request.getRemoteAddr(),
                        accessDeniedException.getClass().getSimpleName(),
                        accessDeniedException.getMessage()
                    );
                    response.sendError(HttpStatus.FORBIDDEN.value(), "Acesso negado");
                })
                .defaultAuthenticationEntryPointFor(
                    (request, response, authException) -> {
                        logger.warn(
                            "Requisição não autenticada: {} {} de {}",
                            request.getMethod(),
                            request.getRequestURI(),
                            request.getRemoteAddr()
                        );
                        response.sendError(HttpStatus.UNAUTHORIZED.value());
                    },
                    PathPatternRequestMatcher.withDefaults().matcher("/api/**")))
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED));
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        http.addFilterBefore(rateLimitFilter,  JwtAuthenticationFilter.class);
        return http.build();
    }

    private boolean isJwtRequest(jakarta.servlet.http.HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        return authorization != null && authorization.startsWith("Bearer ");
    }

    @Bean
    org.springframework.security.authentication.AuthenticationManager authenticationManager(
        AuthenticationConfiguration authenticationConfiguration
    ) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(){
        CorsConfiguration configuration = new CorsConfiguration();
        
        configuration.setAllowedOrigins(
            List.of(frontUrl)
        );

        configuration.setAllowedMethods(
            List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
        );

        configuration.setAllowedHeaders(
            List.of("Authorization", "Content-Type", "X-XSRF-TOKEN")
        );

        configuration.setExposedHeaders(
            List.of(HttpHeaders.RETRY_AFTER)
        );

        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    @Bean
    PasswordEncoder encoder(){
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilterRegistration(JwtAuthenticationFilter filter){
        FilterRegistrationBean<JwtAuthenticationFilter>  registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return  registration;
    }
}
