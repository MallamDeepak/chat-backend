package com.chatsphere.api.auth;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chatsphere.api.auth.dto.AuthResponse;
import com.chatsphere.api.auth.dto.LoginRequest;
import com.chatsphere.api.auth.dto.RegisterRequest;
import com.chatsphere.api.auth.dto.UserDto;
import com.chatsphere.api.auth.model.AppUser;
import com.chatsphere.api.auth.service.InMemoryAuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final InMemoryAuthService authService;

    public AuthController(InMemoryAuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        try {
            AppUser user = authService.register(request);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(toAuthResponse(user));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            AppUser user = authService.login(request);
            return ResponseEntity.ok(toAuthResponse(user));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", ex.getMessage()));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@RequestHeader(value = "Authorization", required = false) String authorization) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Missing or invalid token"));
        }

        return authService.findByIdentifier(tokenUser.get().getEmail())
                .map(this::toAuthResponse)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Invalid token")));
    }

    @GetMapping("/users")
    public ResponseEntity<?> users(@RequestHeader(value = "Authorization", required = false) String authorization) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Missing or invalid token"));
        }

        Long currentUserId = tokenUser.get().getId();
        List<UserDto> users = authService.listUsers().stream()
                .filter(user -> !user.getId().equals(currentUserId))
                .map(user -> new UserDto(user.getId(), user.getUsername(), user.getEmail()))
                .toList();

        return ResponseEntity.ok(users);
    }

    private Optional<AppUser> resolveTokenUser(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer demo-token-")) {
            return Optional.empty();
        }
        String identifier = authorization.replace("Bearer demo-token-", "").trim();
        return authService.findByIdentifier(identifier);
    }

    private AuthResponse toAuthResponse(AppUser user) {
        String token = "demo-token-" + user.getEmail();
        UserDto userDto = new UserDto(user.getId(), user.getUsername(), user.getEmail());
        return new AuthResponse(token, userDto);
    }
}
