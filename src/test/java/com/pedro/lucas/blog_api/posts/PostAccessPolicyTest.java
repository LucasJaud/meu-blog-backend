package com.pedro.lucas.blog_api.posts;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;

class PostAccessPolicyTest {

    private final PostAccessPolicy policy = new PostAccessPolicy();

    @Test
    void nullAuthentication_deniesDraftAccess() {
        assertThat(policy.hasDraftPermission(null)).isFalse();
    }

    @Test
    void anonymous_deniesDraftAccess() {
        Authentication authentication = new AnonymousAuthenticationToken(
            "key",
            "anonymousUser",
            AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
        );

        assertThat(policy.hasDraftPermission(authentication)).isFalse();
    }

    @Test
    void visitor_deniesDraftAccess() {
        assertThat(policy.hasDraftPermission(authenticated("VISITOR"))).isFalse();
    }

    @Test
    void owner_allowsDraftAccess() {
        assertThat(policy.hasDraftPermission(authenticated("OWNER"))).isTrue();
    }

    @Test
    void admin_allowsDraftAccess() {
        assertThat(policy.hasDraftPermission(authenticated("ADMIN"))).isTrue();
    }

    private Authentication authenticated(String role) {
        return UsernamePasswordAuthenticationToken.authenticated(
            "user",
            null,
            AuthorityUtils.createAuthorityList(role)
        );
    }
}
