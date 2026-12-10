package com.pedro.lucas.blog_api.auth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.pedro.lucas.blog_api.auth.DTOs.AuthResponse;
import com.pedro.lucas.blog_api.auth.DTOs.LoginRequest;
import com.pedro.lucas.blog_api.auth.DTOs.RegisterRequest;
import com.pedro.lucas.blog_api.auth.DTOs.UserResponse;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenCookie;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth") 
public class AuthController {

    private static final String NO_STORE = "no-store";

    private final AuthService service;
    private final RefreshTokenCookie refreshTokenCookie;

    public AuthController(AuthService service, RefreshTokenCookie refreshTokenCookie){
        this.service = service;
        this.refreshTokenCookie = refreshTokenCookie;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthService.AuthResult result = service.login(request.username(), request.password());
        response.setHeader(HttpHeaders.CACHE_CONTROL, NO_STORE);
        response.addHeader(HttpHeaders.SET_COOKIE,
            refreshTokenCookie.create(result.refreshToken().token()).toString());
        return result.response();
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(
        @CookieValue(name = RefreshTokenCookie.COOKIE_NAME, required = false) String refreshToken,
        HttpServletResponse response
    ) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing refresh token");
        }

        AuthService.AuthResult result = service.refresh(refreshToken);
        response.setHeader(HttpHeaders.CACHE_CONTROL, NO_STORE);
        response.addHeader(HttpHeaders.SET_COOKIE,
            refreshTokenCookie.create(result.refreshToken().token()).toString());
        return result.response();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
        @CookieValue(name = RefreshTokenCookie.COOKIE_NAME, required = false) String refreshToken,
        HttpServletResponse response
    ) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            service.logout(refreshToken);
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, NO_STORE);
        response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.clear().toString());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Void> handleAuthenticationException() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
}
