package com.sentryai.controller;

import com.sentryai.model.User;
import com.sentryai.repository.UserRepository;
import com.sentryai.security.JwtTokenProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

/**
 * Authentication controller.
 * POST /api/auth/register  — user registration
 * POST /api/auth/login     — returns JWT access + refresh tokens
 * POST /api/auth/refresh   — exchange refresh token for new access token
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authManager;
    private final JwtTokenProvider tokenProvider;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // ─── Register ─────────────────────────────────────────────────────────

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(AuthResponse.error("Email already registered"));
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setDisplayName(request.getDisplayName());
        user.setRole(User.Role.USER);
        userRepository.save(user);

        log.info("New user registered: {}", request.getEmail());

        String accessToken = tokenProvider.generateTokenForUser(user.getEmail());
        String refreshToken = tokenProvider.generateRefreshToken(user.getEmail());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(AuthResponse.success(accessToken, refreshToken, user));
    }

    // ─── Login ────────────────────────────────────────────────────────────

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        Authentication auth = authManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));

        String accessToken = tokenProvider.generateToken(auth);
        String refreshToken = tokenProvider.generateRefreshToken(request.getEmail());

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow();

        log.info("User logged in: {}", request.getEmail());
        return ResponseEntity.ok(AuthResponse.success(accessToken, refreshToken, user));
    }

    // ─── Refresh token ────────────────────────────────────────────────────

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody RefreshRequest request) {
        if (!tokenProvider.validateToken(request.getRefreshToken())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(AuthResponse.error("Invalid or expired refresh token"));
        }
        String email = tokenProvider.getEmailFromToken(request.getRefreshToken());
        String newAccessToken = tokenProvider.generateTokenForUser(email);

        User user = userRepository.findByEmail(email).orElseThrow();
        return ResponseEntity.ok(AuthResponse.success(
                newAccessToken, request.getRefreshToken(), user));
    }

    // ─── DTOs ─────────────────────────────────────────────────────────────

    @Data
    public static class RegisterRequest {
        @Email @NotBlank private String email;
        @NotBlank @Size(min = 8) private String password;
        @NotBlank private String displayName;
    }

    @Data
    public static class LoginRequest {
        @Email @NotBlank private String email;
        @NotBlank private String password;
    }

    @Data
    public static class RefreshRequest {
        @NotBlank private String refreshToken;
    }

    @Data
    @Builder
    public static class AuthResponse {
        private String accessToken;
        private String refreshToken;
        private String email;
        private String displayName;
        private String role;
        private String userId;
        private String error;

        public static AuthResponse success(String access, String refresh, User user) {
            return AuthResponse.builder()
                    .accessToken(access)
                    .refreshToken(refresh)
                    .email(user.getEmail())
                    .displayName(user.getDisplayName())
                    .role(user.getRole().name())
                    .userId(user.getId().toString())
                    .build();
        }

        public static AuthResponse error(String message) {
            return AuthResponse.builder().error(message).build();
        }
    }
}
