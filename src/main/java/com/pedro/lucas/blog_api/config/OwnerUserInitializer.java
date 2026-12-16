package com.pedro.lucas.blog_api.config;

import java.util.Optional;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class OwnerUserInitializer implements ApplicationRunner{

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final OwnerProperties ownerProperties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!ownerProperties.enabled()) {
            log.info("Bootstrap do usuário OWNER desabilitado.");
            return;
        }

        requireConfigured("OWNER_USERNAME", ownerProperties.username());
        requireConfigured("OWNER_NAME", ownerProperties.name());
        requireConfigured("OWNER_PASSWORD", ownerProperties.password());

        Optional<User> existing = repository.findByUsername(ownerProperties.username());
        if (existing.isPresent()) {
            if (existing.get().getRole() == Role.OWNER) {
                log.info("Usuário OWNER já existe, nada a fazer.");
                return;
            }
        }

        User user = new User();
        user.setName(ownerProperties.name());
        user.setUsername(ownerProperties.username());
        user.setPassword(passwordEncoder.encode(ownerProperties.password()));
        user.setRole(Role.OWNER);

        repository.save(user);
        log.info("Usuário OWNER criado.");
    }

    private void requireConfigured(String envVariable, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(envVariable + " é obrigatória quando o bootstrap do OWNER está habilitado.");
        }
    }
    
}
