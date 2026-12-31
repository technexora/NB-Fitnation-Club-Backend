package com.fitnationclub.api.dto;

import com.fitnationclub.api.entity.MemberStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class MemberDtos {

    private MemberDtos() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateMemberRequest {
        private String memberCode; // Optional: auto-generated if blank

        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        private String fullName;

        @NotBlank(message = "Mobile number is required")
        @Size(min = 8, max = 30)
        private String phone;

        @Email(message = "Invalid email format")
        private String email;

        @NotNull(message = "Joining date is required")
        private LocalDate joiningDate;

        private LocalDate validityDate;

        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 100)
        private String username;

        @NotBlank(message = "Password is required")
        @Size(min = 4, max = 100)
        private String password;

        private MemberStatus status = MemberStatus.ACTIVE;

        // Optional base64 photo & ML Kit face embedding JSON array
        private String facePhotoBase64;
        private String faceEmbedding;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateMemberRequest {
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        private String fullName;

        @NotBlank(message = "Mobile number is required")
        @Size(min = 8, max = 30)
        private String phone;

        @Email(message = "Invalid email format")
        private String email;

        @NotNull(message = "Joining date is required")
        private LocalDate joiningDate;

        private LocalDate validityDate;

        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 100)
        private String username;

        private String password; // Optional: only updated if provided

        @NotNull(message = "Account status is required")
        private MemberStatus status;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusUpdateRequest {
        @NotNull(message = "Status is required")
        private MemberStatus status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MemberResponse {
        private Long id;
        private String memberCode;
        private String fullName;
        private String phone;
        private String email;
        private LocalDate joiningDate;
        private LocalDate validityDate;
        private Long daysUntilExpiry;
        private boolean membershipExpired;
        private boolean expiringSoon;
        private String username;
        private MemberStatus status;
        private boolean faceRegistered;
        private String faceImageUrl;
        private Instant createdAt;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MemberDetailsResponse {
        private MemberResponse member;
        private long daysPresentThisMonth;
        private long daysAbsentThisMonth;
        private long totalVisits;
        private int avgWorkoutMinutes;
        private double attendanceRate;
        private Instant lastCheckIn;
        private List<AttendanceDtos.AttendanceRecordResponse> recentLogs;
    }
}
