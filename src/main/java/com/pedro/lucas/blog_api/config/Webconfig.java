package com.pedro.lucas.blog_api.config;

import com.pedro.lucas.blog_api.auth.Oauth.OAuthSucessHandler;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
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
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.pedro.lucas.blog_api.auth.jwt.JwtAuthenticationFilter;

@Configuration 
@EnableWebSecurity 
public class Webconfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final OAuthSucessHandler oAuthSuccessHandler;

    public Webconfig(JwtAuthenticationFilter jwtAuthenticationFilter, OAuthSucessHandler oAuthSucessHandler) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.oAuthSuccessHandler = oAuthSucessHandler;
    }

    @Value("${front.url}") 
    private String frontUrl;

    @Value("${app.auth.csrf-cookie.secure:true}")
    private boolean csrfCookieSecure;

    @Value("${app.auth.csrf-cookie.same-site:Lax}")
    private String csrfCookieSameSite;

    @Value("${app.auth.csrf-cookie.http-only:true}")
    private boolean csrfCookieHttpOnly;
    
    @Bean 
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        CookieCsrfTokenRepository csrfTokenRepository = new CookieCsrfTokenRepository();
        csrfTokenRepository.setCookieCustomizer(cookie -> cookie
            .httpOnly(csrfCookieHttpOnly)
            .secure(csrfCookieSecure)
            .sameSite(csrfCookieSameSite));

        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfTokenRepository)
                // O SPA recebe o token bruto via GET /api/v1/auth/csrf e o devolve
                // no header X-XSRF-TOKEN. Sem BREACH (sem XOR) o token do corpo
                // bate com o valor persistido no cookie.
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                .ignoringRequestMatchers(this::isJwtRequest)
            )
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
                    "/actuator/health"
                ).permitAll();
                
                auth.requestMatchers(HttpMethod.POST,"/api/v1/posts/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.PUT,"/api/v1/posts/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.DELETE,"/api/v1/posts/**").hasAnyAuthority("OWNER","ADMIN");
                auth.requestMatchers(HttpMethod.GET,"/api/v1/posts/**").permitAll();
                auth.requestMatchers("/api/v1/category/**").hasAnyAuthority("OWNER","ADMIN");
                auth.anyRequest().authenticated();
            })
            .oauth2Login(oauth2 -> oauth2
                .successHandler(oAuthSuccessHandler)
                .failureUrl(frontUrl + "/oauth/failure?reason=oauth_failed")
            )
            .exceptionHandling(exception -> exception
                .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                PathPatternRequestMatcher.withDefaults().matcher("/api/**")))
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED));
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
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

}
