package com.fitnationclub.api.service;

import com.fitnationclub.api.config.AppProperties;
import com.fitnationclub.api.dto.SettingsDtos;
import com.fitnationclub.api.entity.GymSettings;
import com.fitnationclub.api.exception.ApiException;
import com.fitnationclub.api.repository.GymSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
public class GymSettingsService {

    private static final DateTimeFormatter TIME_LABEL = DateTimeFormatter.ofPattern("h:mm a");

    private final GymSettingsRepository repository;
    private final AppProperties properties;

    @Transactional
    public GymSettings getOrCreateEntity() {
        return repository.findFirstByOrderByIdAsc().orElseGet(() -> {
            GymSettings created = GymSettings.builder()
                .clubName("FIT NATION CLUB")
                .openTime(LocalTime.parse(properties.getGym().getDefaultOpenTime()))
                .closeTime(LocalTime.parse(properties.getGym().getDefaultCloseTime()))
                .faceMatchThreshold(properties.getGym().getDefaultFaceThreshold())
                .timezone(properties.getGym().getTimezone())
                .build();
            return repository.save(created);
        });
    }

    public SettingsDtos.GymSettingsResponse getSettings() {
        return toResponse(getOrCreateEntity());
    }

    @Transactional
    public SettingsDtos.GymSettingsResponse updateSettings(SettingsDtos.UpdateGymSettingsRequest req) {
        if (!req.getCloseTime().isAfter(req.getOpenTime())) {
            throw ApiException.badRequest("INVALID_HOURS", "Closing time must be after opening time.");
        }
        GymSettings settings = getOrCreateEntity();
        settings.setClubName(req.getClubName().trim());
        settings.setOpenTime(req.getOpenTime());
        settings.setCloseTime(req.getCloseTime());
        settings.setFaceMatchThreshold(req.getFaceMatchThreshold());
        settings.setTimezone(req.getTimezone().trim());
        return toResponse(repository.save(settings));
    }

    public boolean isWithinGymHours(Instant instant) {
        GymSettings s = getOrCreateEntity();
        // 24-hour open mode (00:00 - 23:59)
        if (s.getOpenTime().equals(LocalTime.MIDNIGHT)
            && (s.getCloseTime().equals(LocalTime.of(23, 59))
                || s.getCloseTime().equals(LocalTime.of(23, 59, 59)))) {
            return true;
        }
        ZoneId zone = safeZone(s.getTimezone());
        LocalTime local = ZonedDateTime.ofInstant(instant, zone).toLocalTime();
        return !local.isBefore(s.getOpenTime()) && !local.isAfter(s.getCloseTime());
    }

    public LocalDate todayLocalDate() {
        GymSettings s = getOrCreateEntity();
        return LocalDate.now(safeZone(s.getTimezone()));
    }

    public String formatHoursLabel(GymSettings s) {
        if (s.getOpenTime().equals(LocalTime.MIDNIGHT)
            && (s.getCloseTime().equals(LocalTime.of(23, 59))
                || s.getCloseTime().equals(LocalTime.of(23, 59, 59)))) {
            return "24 Hours (Open)";
        }
        return s.getOpenTime().format(TIME_LABEL) + " – " + s.getCloseTime().format(TIME_LABEL);
    }

    public ZoneId safeZone(String timezone) {
        try {
            return ZoneId.of(timezone);
        } catch (Exception ex) {
            return ZoneId.of("Asia/Kolkata");
        }
    }

    public SettingsDtos.GymSettingsResponse toResponse(GymSettings s) {
        return SettingsDtos.GymSettingsResponse.builder()
            .id(s.getId())
            .clubName(s.getClubName())
            .openTime(s.getOpenTime())
            .closeTime(s.getCloseTime())
            .gymHoursLabel(formatHoursLabel(s))
            .faceMatchThreshold(s.getFaceMatchThreshold())
            .timezone(s.getTimezone())
            .createdAt(s.getCreatedAt())
            .updatedAt(s.getUpdatedAt())
            .build();
    }
}
