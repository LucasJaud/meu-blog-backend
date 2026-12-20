package com.pedro.lucas.blog_api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService userDetailsService;

    @Test
    void loadUserByUsername_existingUser_returnsUser() {
        // Given
        User user = User.builder()
            .username("reader")
            .role(Role.VISITOR)
            .build();
        when(userRepository.findByUsername("reader")).thenReturn(Optional.of(user));

        // When
        UserDetails actualUser = userDetailsService.loadUserByUsername("reader");

        // Then
        assertThat(actualUser).isSameAs(user);
    }

    @Test
    void loadUserByUsername_unknownUsername_throwsUsernameNotFoundException() {
        // Given
        when(userRepository.findByUsername("missing")).thenReturn(Optional.empty());

        // When-Then
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("missing"))
            .isInstanceOf(UsernameNotFoundException.class)
            .hasMessage("Usuário não encontrado");
    }
}
