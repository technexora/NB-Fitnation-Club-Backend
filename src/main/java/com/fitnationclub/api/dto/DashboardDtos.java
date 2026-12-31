package com.fitnationclub.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class DashboardDtos {

    private DashboardDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChartPointResponse {
        private String label;
        private long present;
        private long absent;
        private double percentage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardSummaryResponse {
        private LocalDate date;
        private long totalMembers;
        private long activeMembers;
        private long inactiveMembers;
        private long todayPresent;
        private long todayAbsent;
        private double attendancePercentage;
        private String gymHoursLabel;
        private List<ChartPointResponse> weeklyChart;
        private List<AttendanceDtos.AttendanceRecordResponse> recentActivity;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NotificationResponse {
        private Long id;
        private String title;
        private String message;
        private String type;
        private boolean read;
        private Instant createdAt;
        private Instant updatedAt;
    }
}
