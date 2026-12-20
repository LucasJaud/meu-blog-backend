package com.pedro.lucas.blog_api.auth.Oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.err.InvalidOAuthEmailException;
import com.pedro.lucas.blog_api.err.UsernameAlreadyExistsException;

@ExtendWith(MockitoExtension.class)
class OAuthUserServiceTest {

    @Mock
    private OAuthIdentityRepository identities;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OidcUser oidcUser;

    @InjectMocks
    private OAuthUserService oAuthUserService;

    @Test
    void findOrCreate_existingIdentity_returnsUserWithoutSaving() {
        // Given
        User linkedUser = User.builder()
            .username("reader@test.com")
            .role(Role.VISITOR)
            .build();
        OAuthIdentity identity = new OAuthIdentity();
        identity.setUser(linkedUser);
        when(oidcUser.getSubject()).thenReturn("sub-1");
        when(identities.findByProviderAndProviderUserId("google", "sub-1"))
            .thenReturn(Optional.of(identity));

        // When
        User actualUser = oAuthUserService.findOrCreate("google", oidcUser);

        // Then
        assertThat(actualUser).isSameAs(linkedUser);
        verifyNoInteractions(userRepository);
        verify(identities, never()).save(any(OAuthIdentity.class));
    }

    @Test
    void findOrCreate_newVerifiedEmail_createsVisitorAndIdentity() {
        // Given
        when(oidcUser.getSubject()).thenReturn("sub-1");
        when(identities.findByProviderAndProviderUserId("google", "sub-1"))
            .thenReturn(Optional.empty());
        when(oidcUser.getEmail()).thenReturn("reader@test.com");
        when(oidcUser.getEmailVerified()).thenReturn(Boolean.TRUE);
        when(oidcUser.getFullName()).thenReturn("Reader");
        when(userRepository.findByUsername("reader@test.com")).thenReturn(Optional.empty());
        User savedUser = User.builder()
            .id(1)
            .username("reader@test.com")
            .name("Reader")
            .role(Role.VISITOR)
            .build();
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        // When
        User actualUser = oAuthUserService.findOrCreate("google", oidcUser);

        // Then
        assertThat(actualUser).isSameAs(savedUser);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User actualNewUser = userCaptor.getValue();
        assertThat(actualNewUser.getUsername()).isEqualTo("reader@test.com");
        assertThat(actualNewUser.getName()).isEqualTo("Reader");
        assertThat(actualNewUser.getPassword()).isNull();
        assertThat(actualNewUser.getRole()).isEqualTo(Role.VISITOR);

        ArgumentCaptor<OAuthIdentity> identityCaptor = ArgumentCaptor.forClass(OAuthIdentity.class);
        verify(identities).save(identityCaptor.capture());
        OAuthIdentity actualIdentity = identityCaptor.getValue();
        assertThat(actualIdentity.getProvider()).isEqualTo("google");
        assertThat(actualIdentity.getProviderUserId()).isEqualTo("sub-1");
        assertThat(actualIdentity.getUser()).isSameAs(savedUser);
    }

    @Test
    void findOrCreate_verifiedEmailBelongsToLocalUser_throwsUsernameAlreadyExists() {
        // Given
        User existingUser = User.builder()
            .username("reader@test.com")
            .role(Role.VISITOR)
            .build();
        when(oidcUser.getSubject()).thenReturn("sub-1");
        when(identities.findByProviderAndProviderUserId("google", "sub-1"))
            .thenReturn(Optional.empty());
        when(oidcUser.getEmail()).thenReturn("reader@test.com");
        when(oidcUser.getEmailVerified()).thenReturn(Boolean.TRUE);
        when(userRepository.findByUsername("reader@test.com")).thenReturn(Optional.of(existingUser));

        // When-Then
        assertThatThrownBy(() -> oAuthUserService.findOrCreate("google", oidcUser))
            .isInstanceOf(UsernameAlreadyExistsException.class)
            .hasMessage("reader@test.com");
        verify(userRepository, never()).save(any(User.class));
        verify(identities, never()).save(any(OAuthIdentity.class));
    }

    @Test
    void findOrCreate_nullEmail_throwsInvalidOAuthEmail() {
        // Given
        when(oidcUser.getSubject()).thenReturn("sub-1");
        when(identities.findByProviderAndProviderUserId("google", "sub-1"))
            .thenReturn(Optional.empty());

        // When-Then
        assertThatThrownBy(() -> oAuthUserService.findOrCreate("google", oidcUser))
            .isInstanceOf(InvalidOAuthEmailException.class)
            .hasMessage("O provedor OAuth não retornou um e-mail verificado");
        verifyNoInteractions(userRepository);
    }

    @Test
    void findOrCreate_unverifiedEmail_throwsInvalidOAuthEmail() {
        // Given
        when(oidcUser.getSubject()).thenReturn("sub-1");
        when(identities.findByProviderAndProviderUserId("google", "sub-1"))
            .thenReturn(Optional.empty());
        when(oidcUser.getEmail()).thenReturn("reader@test.com");
        when(oidcUser.getEmailVerified()).thenReturn(Boolean.FALSE);

        // When-Then
        assertThatThrownBy(() -> oAuthUserService.findOrCreate("google", oidcUser))
            .isInstanceOf(InvalidOAuthEmailException.class)
            .hasMessage("O provedor OAuth não retornou um e-mail verificado");
        verify(userRepository, never()).findByUsername(anyString());
        verify(userRepository, never()).save(any(User.class));
    }
}
