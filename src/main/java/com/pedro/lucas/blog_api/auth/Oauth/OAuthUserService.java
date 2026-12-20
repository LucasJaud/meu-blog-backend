package com.pedro.lucas.blog_api.auth.Oauth;

import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.err.InvalidOAuthEmailException;
import com.pedro.lucas.blog_api.err.UsernameAlreadyExistsException;

import jakarta.transaction.Transactional;

@Service 
public class OAuthUserService {
    
    private final UserRepository userRepository;
    private final OAuthIdentityRepository identities;

    public OAuthUserService(OAuthIdentityRepository identities, UserRepository userRepository){
        this.userRepository = userRepository;
        this.identities = identities;
    }

    @Transactional 
    public User findOrCreate(String provider, OidcUser oidc){
        String sub = oidc.getSubject();

        var existing = identities.findByProviderAndProviderUserId(provider, sub);
        if (existing.isPresent()) {
            return existing.get().getUser();
        }

        String email = oidc.getEmail();
        if (email == null || email.isBlank() || !Boolean.TRUE.equals(oidc.getEmailVerified())) {
            throw new InvalidOAuthEmailException("O provedor OAuth não retornou um e-mail verificado");
        }

        if (userRepository.findByUsername(email).isPresent()) {
            throw new UsernameAlreadyExistsException(email);
        }

        User user = User.builder()
            .username(email)
            .name(oidc.getFullName())
            .password(null)
            .role(Role.VISITOR)
            .build();
        user = userRepository.save(user);
    
        OAuthIdentity identity = new OAuthIdentity();
        identity.setProvider(provider);
        identity.setProviderUserId(sub);
        identity.setUser(user);
        identities.save(identity);

        return user;
    }
}
