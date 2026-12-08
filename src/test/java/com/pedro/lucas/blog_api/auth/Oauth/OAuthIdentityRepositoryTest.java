package com.pedro.lucas.blog_api.auth.Oauth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.support.PostgresTestContainer;

@DataJpaTest(properties = "spring.jpa.show-sql=false")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
class OAuthIdentityRepositoryTest {

    @Autowired
    private OAuthIdentityRepository identityRepository;

    @Autowired
    private UserRepository userRepository;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        PostgresTestContainer.registerDatasource(registry);
    }

    @Test
    void findByProviderAndProviderUserId_existingIdentity_returnsIdentity() {
        // Given
        persistIdentity("google", "sub-1", "reader@test.com");

        // When
        var actualIdentity = identityRepository.findByProviderAndProviderUserId("google", "sub-1");

        // Then
        assertThat(actualIdentity).isPresent();
        assertThat(actualIdentity.get().getProvider()).isEqualTo("google");
        assertThat(actualIdentity.get().getProviderUserId()).isEqualTo("sub-1");
        assertThat(actualIdentity.get().getUser().getUsername()).isEqualTo("reader@test.com");
    }

    @Test
    void findByProviderAndProviderUserId_unknownProvider_returnsEmpty() {
        // Given
        persistIdentity("google", "sub-1", "reader@test.com");

        // When
        var actualIdentity = identityRepository.findByProviderAndProviderUserId("github", "sub-1");

        // Then
        assertThat(actualIdentity).isEmpty();
    }

    @Test
    void findByProviderAndProviderUserId_unknownProviderUserId_returnsEmpty() {
        // Given
        persistIdentity("google", "sub-1", "reader@test.com");

        // When
        var actualIdentity = identityRepository.findByProviderAndProviderUserId("google", "sub-2");

        // Then
        assertThat(actualIdentity).isEmpty();
    }

    private void persistIdentity(String provider, String providerUserId, String username) {
        User user = userRepository.save(User.builder()
            .username(username)
            .name("Reader")
            .role(Role.VISITOR)
            .build());

        OAuthIdentity identity = new OAuthIdentity();
        identity.setProvider(provider);
        identity.setProviderUserId(providerUserId);
        identity.setUser(user);
        identityRepository.save(identity);
    }
}
