package com.pedro.lucas.blog_api.auth.Oauth;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthIdentityRepository extends JpaRepository<OAuthIdentity, Integer>{
    Optional<OAuthIdentity> findByProviderAndProviderUserId(String provider, String providerUserId);
}
