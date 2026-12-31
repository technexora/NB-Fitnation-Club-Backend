package com.fitnationclub.api.dto;

import com.fitnationclub.api.entity.Role;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

public final class AuthDtos {

    private AuthDtos() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BootstrapAdminRequest {
        @NotBlank(message = "Username is required")
        private String username;

        @NotBlank(message = "Password is required")
        private String password;

        @NotBlank(message = "Display name is required")
        private String displayName;

        private String email;
        private String phone;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginRequest {
        @NotBlank(message = "Username or Member ID is required")
        private String username;

        @NotBlank(message = "Password is required")
        private String password;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserSessionResponse {
        private Long id;
        private String username;
        private String displayName;
        private Role role;
        private String memberCode;
        private String email;
        private String phone;
        private boolean faceRegistered;
        private LocalDate validityDate;
        private Long daysUntilExpiry;
        private boolean membershipExpired;
        private boolean expiringSoon;
        private Instant createdAt;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginResponse {
        private String accessToken;
        @Builder.Default
        private String tokenType = "Bearer";
        private long expiresInMs;
        private UserSessionResponse user;
    }
}
