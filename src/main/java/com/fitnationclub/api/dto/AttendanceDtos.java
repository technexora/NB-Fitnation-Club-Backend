package com.fitnationclub.api.dto;

import com.fitnationclub.api.entity.AttendanceStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class AttendanceDtos {

    private AttendanceDtos() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Base64CheckInRequest {
        private String selfieBase64;
        private String embedding;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerifyCheckInRequest {
        private boolean verified;
        private Double matchScore;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttendanceRecordResponse {
        private Long id;
        private String memberCode;
        private String memberName;
        private LocalDate attendanceDate;
        private Instant checkInTime;
        private Instant checkOutTime;
        private Integer durationMinutes;
        private String durationFormatted;
        private AttendanceStatus status;
        private boolean faceVerified;
        private Double faceMatchScore;
        private boolean timeValid;
        private String checkInSelfieUrl;
        private Instant createdAt;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttendanceSummaryListResponse {
        private LocalDate date;
        private long totalMembers;
        private long presentCount;
        private long absentCount;
        private double attendancePercentage;
        private List<AttendanceRecordResponse> records;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TodayMemberAttendanceResponse {
        private LocalDate date;
        private Instant serverTime;
        private boolean withinGymHours;
        private String gymHoursLabel;
        private boolean faceRegistered;
        private LocalDate validityDate;
        private Long daysUntilExpiry;
        private boolean membershipExpired;
        private boolean expiringSoon;
        private String expiryMessage;
        private String state; // NOT_CHECKED_IN, CHECKED_IN, CHECKED_OUT
        private Instant checkInTime;
        private Instant checkOutTime;
        private Integer durationMinutes;
        private String durationFormatted;
        private Double faceMatchScore;
        private String checkInSelfieUrl;
        private Instant createdAt;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PunchResultResponse {
        private String status;
        private String message;
        private double faceMatchScore;
        private boolean timeValid;
        private Instant punchTime;
        private Integer durationMinutes;
        private String durationFormatted;
        private AttendanceRecordResponse record;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FaceUploadResponse {
        private String memberCode;
        private boolean faceRegistered;
        private String faceImageUrl;
        private long fileSize;
        private String contentType;
        private Instant updatedAt;
    }
}
