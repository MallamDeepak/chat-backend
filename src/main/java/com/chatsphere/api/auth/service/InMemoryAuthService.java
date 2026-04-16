package com.chatsphere.api.auth.service;

import java.util.List;
import java.util.Optional;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.chatsphere.api.auth.dto.LoginRequest;
import com.chatsphere.api.auth.dto.RegisterRequest;
import com.chatsphere.api.auth.model.AppUser;
import com.chatsphere.api.auth.repository.AppUserRepository;

@Service
public class InMemoryAuthService {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);
    private final AppUserRepository appUserRepository;

    public InMemoryAuthService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    public AppUser register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        String normalizedUsername = request.username().trim();

        if (appUserRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("Email already exists");
        }
        if (appUserRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new IllegalArgumentException("Username already exists");
        }

        AppUser user = new AppUser(
                request.username().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password())
        );

        return appUserRepository.save(user);
    }

    public AppUser login(LoginRequest request) {
        AppUser user = findByIdentifier(request.identifier())
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid credentials");
        }

        return user;
    }

    public Optional<AppUser> findByIdentifier(String identifier) {
        String normalized = identifier.trim().toLowerCase();
        Optional<AppUser> byEmailResult = appUserRepository.findByEmail(normalized);
        if (byEmailResult.isPresent()) {
            return byEmailResult;
        }
        return appUserRepository.findByUsernameIgnoreCase(identifier.trim());
    }

    public List<AppUser> listUsers() {
        return appUserRepository.findAll();
    }
}
