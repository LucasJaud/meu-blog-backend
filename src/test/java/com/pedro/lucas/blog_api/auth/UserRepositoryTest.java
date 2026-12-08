package com.pedro.lucas.blog_api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.pedro.lucas.blog_api.support.PostgresTestContainer;

@DataJpaTest(properties = "spring.jpa.show-sql=false")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        PostgresTestContainer.registerDatasource(registry);
    }

    @Test
    void findByUsername_existingUser_returnsUser() {
        // Given
        User savedUser = userRepository.save(newVisitor("reader"));
        userRepository.flush();

        // When
        var actualUser = userRepository.findByUsername("reader");

        // Then
        assertThat(actualUser).isPresent();
        assertThat(actualUser.get().getId()).isEqualTo(savedUser.getId());
        assertThat(actualUser.get().getUsername()).isEqualTo("reader");
        assertThat(actualUser.get().getRole()).isEqualTo(Role.VISITOR);
    }

    @Test
    void findByUsername_unknownUsername_returnsEmpty() {
        // Given
        userRepository.save(newVisitor("reader"));
        userRepository.flush();

        // When
        var actualUser = userRepository.findByUsername("missing");

        // Then
        assertThat(actualUser).isEmpty();
    }

    @Test
    void existsByUsername_existingUser_returnsTrue() {
        // Given
        userRepository.save(newVisitor("reader"));
        userRepository.flush();

        // When
        boolean actualResult = userRepository.existsByUsername("reader");

        // Then
        assertThat(actualResult).isTrue();
    }

    @Test
    void existsByUsername_unknownUsername_returnsFalse() {
        // Given
        userRepository.save(newVisitor("reader"));
        userRepository.flush();

        // When
        boolean actualResult = userRepository.existsByUsername("missing");

        // Then
        assertThat(actualResult).isFalse();
    }

    @Test
    void save_userWithDuplicateUsername_throwsDataIntegrityViolation() {
        // Given
        userRepository.saveAndFlush(newVisitor("reader"));

        // When-Then
        assertThatThrownBy(() -> userRepository.saveAndFlush(newVisitor("reader")))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private User newVisitor(String username) {
        return User.builder()
            .username(username)
            .name("Reader")
            .password("encoded-password")
            .role(Role.VISITOR)
            .build();
    }
}
