package com.pedro.lucas.blog_api.auth.Oauth;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.jwt.JwtService;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenCookie;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService;
import com.pedro.lucas.blog_api.auth.refresh.RefreshTokenService.IssuedRefreshToken;
import com.pedro.lucas.blog_api.err.InvalidOAuthEmailException;
import com.pedro.lucas.blog_api.err.UsernameAlreadyExistsException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class OAuthSucessHandler implements AuthenticationSuccessHandler{
    
    private static final Logger logger = LoggerFactory.getLogger(OAuthSucessHandler.class);

    private final OAuthUserService oAuthUserService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenCookie refreshTokenCookie;

    @Value("${front.url}")
    private String frontUrl;

    public OAuthSucessHandler(
        OAuthUserService oAuthUserService,
        JwtService jwtService,
        RefreshTokenService refreshTokenService,
        RefreshTokenCookie refreshTokenCookie
    ){
        this.jwtService = jwtService;
        this.oAuthUserService = oAuthUserService;
        this.refreshTokenService = refreshTokenService;
        this.refreshTokenCookie = refreshTokenCookie;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        
        OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
        OidcUser oidc = (OidcUser) token.getPrincipal();
        String provider = token.getAuthorizedClientRegistrationId();
        
        try {
            User user = oAuthUserService.findOrCreate(provider, oidc);
            String jwt = jwtService.generateToken(user);
            IssuedRefreshToken refreshToken = refreshTokenService.issue(user);
            request.getSession().invalidate();
            SecurityContextHolder.clearContext();
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            response.addHeader(HttpHeaders.SET_COOKIE,
                refreshTokenCookie.create(refreshToken.token()).toString());
            response.sendRedirect(frontUrl + "/oauth/callback#token=" + jwt);
        } catch (UsernameAlreadyExistsException ex) {
            request.getSession().invalidate();
            SecurityContextHolder.clearContext();
            logger.error("Error: {} for user: {}", ex, oidc.getEmail());
            response.sendRedirect(frontUrl + "/oauth/callback?error=username_already_exists");
        } catch (InvalidOAuthEmailException ex) {
            request.getSession().invalidate();
            SecurityContextHolder.clearContext();
            logger.warn("OAuth login rejected: {}", ex.getMessage());
            response.sendRedirect(frontUrl + "/oauth/callback?error=invalid_email");
        } catch (Exception ex){
            request.getSession().invalidate();
            SecurityContextHolder.clearContext();
            logger.error("Error: {} caused by {}", ex, ex.getMessage());
            response.sendRedirect(frontUrl + "/oauth/callback?error=oauth_failed");
        }
    }
    
}
