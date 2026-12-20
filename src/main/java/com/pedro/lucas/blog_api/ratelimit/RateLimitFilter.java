package com.pedro.lucas.blog_api.ratelimit;

import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService service;

    private static final String AUTH_PATH_PREFIX = "/api/v1/auth/";

    public RateLimitFilter(RateLimitService service) {
        this.service = service;
    }

    @Override
    public boolean shouldNotFilter(HttpServletRequest request){
        String path = request.getRequestURI();
        return "OPTIONS".equalsIgnoreCase(request.getMethod()) || path.startsWith("/actuator/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String url = request.getRequestURI();

        boolean auth = url.startsWith(AUTH_PATH_PREFIX);

        String clientId = request.getRemoteAddr();

        ConsumptionProbe probe = service.tryConsume(clientId, auth);

        if(!probe.isConsumed()){
            long retryAfterSeconds = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8);

            response.getWriter().write("{\"message\":\"Limite de requisições excedido!\"}");
            response.flushBuffer();

            log.warn("IP {} passou do limite de requisições na rota {}",clientId, url);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
