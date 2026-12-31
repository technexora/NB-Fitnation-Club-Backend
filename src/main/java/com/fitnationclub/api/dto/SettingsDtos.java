package com.fitnationclub.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalTime;

public final class SettingsDtos {

    private SettingsDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GymSettingsResponse {
        private Long id;
        private String clubName;
        private LocalTime openTime;
        private LocalTime closeTime;
        private String gymHoursLabel;
        private Double faceMatchThreshold;
        private String timezone;
        private Instant createdAt;
        private Instant updatedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateGymSettingsRequest {
        @NotBlank
        private String clubName;

        @NotNull
        private LocalTime openTime;

        @NotNull
        private LocalTime closeTime;

        @NotNull
        @DecimalMin("50.0")
        @DecimalMax("99.9")
        private Double faceMatchThreshold;

        @NotBlank
        private String timezone;
    }
}
