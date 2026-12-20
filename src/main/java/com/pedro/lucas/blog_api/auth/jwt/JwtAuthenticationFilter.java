package com.pedro.lucas.blog_api.auth.jwt;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.pedro.lucas.blog_api.auth.jwt.JwtService.JwtIdentity;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authorization.substring("Bearer ".length());
        try {
            JwtService.JwtIdentity identity = jwtService.extractIdentity(token);
            logger.info(identity.toString());
            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                var authentication = UsernamePasswordAuthenticationToken.authenticated(
                    identity.username(),
                    null,
                    List.of(new SimpleGrantedAuthority(identity.role().name()))
                );
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        } catch (JwtException | IllegalArgumentException exception) {
            SecurityContextHolder.clearContext();
            logger.warn(
                "Não foi possível autenticar o bearer token em {} {} por {}: {}",
                request.getMethod(),
                request.getRequestURI(),
                request.getRemoteAddr(),
                exception.getClass().getSimpleName()
            );
            logger.debug("Falha na autenticação do bearer token", exception);
        }

        filterChain.doFilter(request, response);
    }
}
