package com.fitnationclub.api.controller;

import com.fitnationclub.api.dto.ApiResponse;
import com.fitnationclub.api.dto.AuthDtos;
import com.fitnationclub.api.security.UserPrincipal;
import com.fitnationclub.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Role-based login for Admin & Gym Members (no public signup)")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/bootstrap-admin")
    @Operation(summary = "One-time setup to create the very first ADMIN (disabled automatically once an admin exists)")
    public ApiResponse<AuthDtos.UserSessionResponse> bootstrapAdmin(
        @Valid @RequestBody AuthDtos.BootstrapAdminRequest request
    ) {
        return ApiResponse.ok("Admin account created successfully", authService.bootstrapFirstAdmin(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Login with username / Member ID / email and password")
    public ApiResponse<AuthDtos.LoginResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return ApiResponse.ok("Login successful", authService.login(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user session")
    public ApiResponse<AuthDtos.UserSessionResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(authService.currentUser(principal));
    }
}
