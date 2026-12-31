package com.fitnationclub.api.controller;

import com.fitnationclub.api.dto.ApiResponse;
import com.fitnationclub.api.dto.SettingsDtos;
import com.fitnationclub.api.service.GymSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/settings")
@RequiredArgsConstructor
@Tag(name = "Admin Settings", description = "Gym hours time validity window & face match threshold")
public class AdminSettingsController {

    private final GymSettingsService settingsService;

    @GetMapping
    @Operation(summary = "Get gym hours and verification settings")
    public ApiResponse<SettingsDtos.GymSettingsResponse> getSettings() {
        return ApiResponse.ok(settingsService.getSettings());
    }

    @PutMapping
    @Operation(summary = "Update gym open/close hours and face match threshold")
    public ApiResponse<SettingsDtos.GymSettingsResponse> updateSettings(
        @Valid @RequestBody SettingsDtos.UpdateGymSettingsRequest request
    ) {
        return ApiResponse.ok("Settings updated", settingsService.updateSettings(request));
    }
}
