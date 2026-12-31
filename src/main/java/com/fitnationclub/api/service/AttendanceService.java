package com.fitnationclub.api.service;

import com.fitnationclub.api.dto.AttendanceDtos;
import com.fitnationclub.api.entity.AttendanceRecord;
import com.fitnationclub.api.entity.AttendanceStatus;
import com.fitnationclub.api.entity.GymSettings;
import com.fitnationclub.api.entity.Member;
import com.fitnationclub.api.entity.MemberFace;
import com.fitnationclub.api.entity.MemberStatus;
import com.fitnationclub.api.entity.NotificationType;
import com.fitnationclub.api.exception.ApiException;
import org.springframework.http.HttpStatus;
import com.fitnationclub.api.repository.AttendanceRecordRepository;
import com.fitnationclub.api.repository.MemberFaceRepository;
import com.fitnationclub.api.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    public static final Set<AttendanceStatus> PRESENT_STATUSES = Set.of(
        AttendanceStatus.PRESENT,
        AttendanceStatus.CHECKED_IN,
        AttendanceStatus.CHECKED_OUT
    );

    private final AttendanceRecordRepository attendanceRepository;
    private final MemberRepository memberRepository;
    private final MemberFaceRepository memberFaceRepository;
    private final GymSettingsService settingsService;
    private final FileStorageService fileStorageService;
    private final FaceMatchService faceMatchService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public AttendanceDtos.AttendanceSummaryListResponse getAdminAttendance(
        String filter,
        LocalDate customDate,
        String search
    ) {
        LocalDate today = settingsService.todayLocalDate();
        LocalDate start;
        LocalDate end = today;

        String normalized = filter == null ? "TODAY" : filter.trim().toUpperCase();
        switch (normalized) {
            case "YESTERDAY" -> {
                start = today.minusDays(1);
                end = start;
            }
            case "THIS_WEEK" -> start = today.minusDays(6);
            case "THIS_MONTH" -> start = today.withDayOfMonth(1);
            case "CUSTOM" -> {
                start = customDate != null ? customDate : today;
                end = start;
            }
            default -> {
                start = today;
                end = today;
            }
        }

        List<AttendanceRecord> list = attendanceRepository.findFiltered(start, end, search);
        long totalMembers = memberRepository.count();
        long presentToday = attendanceRepository.countByAttendanceDateAndStatusIn(today, PRESENT_STATUSES);
        long absentToday = Math.max(0, totalMembers - presentToday);
        double pct = totalMembers == 0 ? 0 : (presentToday * 100.0) / totalMembers;

        return AttendanceDtos.AttendanceSummaryListResponse.builder()
            .date(start)
            .totalMembers(totalMembers)
            .presentCount(presentToday)
            .absentCount(absentToday)
            .attendancePercentage(Math.round(pct * 10.0) / 10.0)
            .records(list.stream().map(AttendanceService::toRecordResponse).toList())
            .build();
    }

    @Transactional(readOnly = true)
    public List<AttendanceDtos.AttendanceRecordResponse> getAttendanceHistory() {
        return attendanceRepository.findAllOrdered()
            .stream()
            .map(AttendanceService::toRecordResponse)
            .toList();
    }

    public AttendanceDtos.TodayMemberAttendanceResponse getMemberToday(Member member) {
        Instant now = Instant.now();
        LocalDate today = settingsService.todayLocalDate();
        GymSettings settings = settingsService.getOrCreateEntity();
        boolean faceRegistered = memberFaceRepository.existsByMemberId(member.getId());
        boolean withinHours = settingsService.isWithinGymHours(now);
        MemberService.ValidityInfo validity = MemberService.computeValidity(
            member.getFullName(),
            member.getValidityDate(),
            today
        );
        notificationService.syncExpiryNotificationForMember(
            member,
            today,
            ZoneId.of(settings.getTimezone())
        );

        AttendanceRecord record = attendanceRepository
            .findByMemberIdAndAttendanceDate(member.getId(), today)
            .orElse(null);

        String state = "NOT_CHECKED_IN";
        Integer durationMins = null;
        if (record != null) {
            if (record.getStatus() == AttendanceStatus.CHECKED_IN) {
                state = "CHECKED_IN";
                if (record.getCheckInTime() != null) {
                    durationMins = (int) Math.max(0, Duration.between(record.getCheckInTime(), now).toMinutes());
                }
            } else if (record.getStatus() == AttendanceStatus.CHECKED_OUT) {
                state = "CHECKED_OUT";
                durationMins = record.getDurationMinutes();
            }
        }

        return AttendanceDtos.TodayMemberAttendanceResponse.builder()
            .date(today)
            .serverTime(now)
            .withinGymHours(withinHours)
            .gymHoursLabel(settingsService.formatHoursLabel(settings))
            .faceRegistered(faceRegistered)
            .validityDate(member.getValidityDate())
            .daysUntilExpiry(validity.daysUntilExpiry())
            .membershipExpired(validity.expired())
            .expiringSoon(validity.expiringSoon())
            .expiryMessage(validity.message())
            .state(state)
            .checkInTime(record != null ? record.getCheckInTime() : null)
            .checkOutTime(record != null ? record.getCheckOutTime() : null)
            .durationMinutes(durationMins)
            .durationFormatted(formatDuration(durationMins))
            .faceMatchScore(record != null ? record.getFaceMatchScore() : null)
            .checkInSelfieUrl(record != null && record.getCheckInSelfiePath() != null
                ? "/api/member/attendance/today/selfie"
                : null)
            .createdAt(record != null ? record.getCreatedAt() : null)
            .updatedAt(record != null ? record.getUpdatedAt() : null)
            .build();
    }

    /**
     * Stores a punch-in after Flutter completes Google ML Kit face detection & matching
     * against the Admin-registered photo. Still strictly verifies:
     * 1. Member is ACTIVE
     * 2. Current time is within gym hours
     * 3. Member has a registered photo in DB
     * 4. Client confirmed face match >= threshold
     */
    @Transactional
    public AttendanceDtos.PunchResultResponse checkInClientVerified(
        Member member,
        boolean verified,
        Double matchScore
    ) {
        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw ApiException.badRequest("MEMBER_INACTIVE", "Your membership account is inactive.");
        }

        Instant now = Instant.now();
        LocalDate today = settingsService.todayLocalDate();
        GymSettings settings = settingsService.getOrCreateEntity();

        if (member.getValidityDate() != null && today.isAfter(member.getValidityDate())) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "MEMBERSHIP_EXPIRED",
                "Your account is blocked. Please pay the membership fee."
            );
        }

        if (!settingsService.isWithinGymHours(now)) {
            throw ApiException.badRequest(
                "OUTSIDE_GYM_HOURS",
                "Attendance check-in is only valid between " + settingsService.formatHoursLabel(settings) + "."
            );
        }

        AttendanceRecord existing = attendanceRepository
            .findByMemberIdAndAttendanceDate(member.getId(), today)
            .orElse(null);
        if (existing != null && existing.getStatus() == AttendanceStatus.CHECKED_IN) {
            throw ApiException.conflict("ALREADY_CHECKED_IN", "You are already checked in for today.");
        }
        if (existing != null && existing.getStatus() == AttendanceStatus.CHECKED_OUT) {
            throw ApiException.conflict("ALREADY_COMPLETED", "Today's attendance session is already completed.");
        }

        if (!memberFaceRepository.existsByMemberId(member.getId())) {
            throw ApiException.badRequest(
                "FACE_NOT_REGISTERED",
                "Face not registered. Please contact Admin to register your photo."
            );
        }

        if (!verified) {
            throw ApiException.badRequest(
                "FACE_NOT_MATCHED",
                "Face verification failed on device. Punch-in rejected."
            );
        }

        double score = matchScore != null ? matchScore : 0.0;
        if (score < settings.getFaceMatchThreshold()) {
            throw ApiException.badRequest(
                "FACE_NOT_MATCHED",
                "Face does not match the registered photo for this account."
            );
        }

        AttendanceRecord record = existing != null ? existing : AttendanceRecord.builder()
            .member(member)
            .attendanceDate(today)
            .build();

        record.setCheckInTime(now);
        record.setCheckOutTime(null);
        record.setDurationMinutes(null);
        record.setStatus(AttendanceStatus.CHECKED_IN);
        record.setCheckInSelfiePath(null);
        record.setFaceMatchScore(score);
        record.setFaceVerified(true);
        record.setTimeValid(true);
        record = attendanceRepository.save(record);

        notificationService.create(
            "Member Checked In",
            member.getFullName() + " punched in via Google ML Kit Face Verify.",
            NotificationType.CHECK_IN
        );

        return AttendanceDtos.PunchResultResponse.builder()
            .status("CHECKED_IN")
            .message("Punch-In Successful!")
            .faceMatchScore(score)
            .timeValid(true)
            .punchTime(now)
            .record(toRecordResponse(record))
            .build();
    }

    @Transactional
    public AttendanceDtos.PunchResultResponse checkIn(
        Member member,
        byte[] capturedSelfieBytes,
        String contentType,
        String capturedEmbeddingJson
    ) {
        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw ApiException.badRequest("MEMBER_INACTIVE", "Your membership account is inactive.");
        }

        Instant now = Instant.now();
        LocalDate today = settingsService.todayLocalDate();
        GymSettings settings = settingsService.getOrCreateEntity();

        // 1. Membership Validity & Gym Time Validity Check
        if (member.getValidityDate() != null && today.isAfter(member.getValidityDate())) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "MEMBERSHIP_EXPIRED",
                "Your account is blocked. Please pay the membership fee."
            );
        }
        if (!settingsService.isWithinGymHours(now)) {
            throw ApiException.badRequest(
                "OUTSIDE_GYM_HOURS",
                "Attendance check-in is only valid between " + settingsService.formatHoursLabel(settings) + "."
            );
        }

        // Prevent duplicate check-in
        AttendanceRecord existing = attendanceRepository
            .findByMemberIdAndAttendanceDate(member.getId(), today)
            .orElse(null);
        if (existing != null && existing.getStatus() == AttendanceStatus.CHECKED_IN) {
            throw ApiException.conflict("ALREADY_CHECKED_IN", "You are already checked in for today.");
        }
        if (existing != null && existing.getStatus() == AttendanceStatus.CHECKED_OUT) {
            throw ApiException.conflict("ALREADY_COMPLETED", "Today's attendance session is already completed.");
        }

        // 2. Registered Face Check & Real Cosine Similarity Verification (strictly per Member ID!)
        MemberFace registeredFace = memberFaceRepository.findByMemberId(member.getId()).orElse(null);
        if (registeredFace == null) {
            throw ApiException.badRequest(
                "FACE_NOT_REGISTERED",
                "Face not registered for Member ID " + member.getMemberCode() + ". Please register your face first."
            );
        }

        byte[] registeredBytes = fileStorageService.readFile(registeredFace.getImagePath());
        FaceMatchService.MatchResult match = faceMatchService.verify(
            registeredFace.getFaceEmbedding(),
            capturedEmbeddingJson,
            registeredBytes,
            capturedSelfieBytes,
            settings.getFaceMatchThreshold()
        );

        if (!match.matched()) {
            throw ApiException.badRequest(match.code(), match.message());
        }

        AttendanceRecord record = existing != null ? existing : AttendanceRecord.builder()
            .member(member)
            .attendanceDate(today)
            .build();

        record.setCheckInTime(now);
        record.setCheckOutTime(null);
        record.setDurationMinutes(null);
        record.setStatus(AttendanceStatus.CHECKED_IN);
        record.setCheckInSelfiePath(null);
        record.setFaceMatchScore(match.confidence());
        record.setFaceVerified(true);
        record.setTimeValid(true);
        record = attendanceRepository.save(record);

        notificationService.create(
            "Member Checked In",
            member.getFullName() + " (" + member.getMemberCode() + ") punched in via Face Verify.",
            NotificationType.CHECK_IN
        );

        return AttendanceDtos.PunchResultResponse.builder()
            .status("CHECKED_IN")
            .message("Punch-In Successful!")
            .faceMatchScore(match.confidence())
            .timeValid(true)
            .punchTime(now)
            .record(toRecordResponse(record))
            .build();
    }

    @Transactional
    public AttendanceDtos.PunchResultResponse checkOut(Member member) {
        LocalDate today = settingsService.todayLocalDate();
        if (member.getValidityDate() != null && today.isAfter(member.getValidityDate())) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "MEMBERSHIP_EXPIRED",
                "Your account is blocked. Please pay the membership fee."
            );
        }
        AttendanceRecord record = attendanceRepository
            .findByMemberIdAndAttendanceDate(member.getId(), today)
            .orElseThrow(() -> ApiException.badRequest("NOT_CHECKED_IN", "You have not checked in today."));

        if (record.getStatus() == AttendanceStatus.CHECKED_OUT) {
            throw ApiException.conflict("ALREADY_CHECKED_OUT", "You have already checked out today.");
        }
        if (record.getStatus() != AttendanceStatus.CHECKED_IN || record.getCheckInTime() == null) {
            throw ApiException.badRequest("NOT_CHECKED_IN", "Check-in is required before check-out.");
        }

        Instant now = Instant.now();
        int minutes = (int) Math.max(0, Duration.between(record.getCheckInTime(), now).toMinutes());

        record.setCheckOutTime(now);
        record.setDurationMinutes(minutes);
        record.setStatus(AttendanceStatus.CHECKED_OUT);
        record = attendanceRepository.save(record);

        return AttendanceDtos.PunchResultResponse.builder()
            .status("CHECKED_OUT")
            .message("Checked out successfully! Total gym duration: " + formatDuration(minutes))
            .faceMatchScore(record.getFaceMatchScore() != null ? record.getFaceMatchScore() : 0.0)
            .timeValid(record.isTimeValid())
            .punchTime(now)
            .durationMinutes(minutes)
            .durationFormatted(formatDuration(minutes))
            .record(toRecordResponse(record))
            .build();
    }

    public byte[] getTodayCheckInSelfie(Member member) {
        LocalDate today = settingsService.todayLocalDate();
        AttendanceRecord record = attendanceRepository
            .findByMemberIdAndAttendanceDate(member.getId(), today)
            .orElse(null);
        if (record == null || record.getCheckInSelfiePath() == null) {
            return new byte[0];
        }
        return fileStorageService.readFile(record.getCheckInSelfiePath());
    }

    public static String formatDuration(Integer minutes) {
        if (minutes == null) return "--";
        int h = minutes / 60;
        int m = minutes % 60;
        if (h == 0) return m + "m";
        return h + "h " + String.format("%02d", m) + "m";
    }

    public static AttendanceDtos.AttendanceRecordResponse toRecordResponse(AttendanceRecord r) {
        return AttendanceDtos.AttendanceRecordResponse.builder()
            .id(r.getId())
            .memberCode(r.getMember().getMemberCode())
            .memberName(r.getMember().getFullName())
            .attendanceDate(r.getAttendanceDate())
            .checkInTime(r.getCheckInTime())
            .checkOutTime(r.getCheckOutTime())
            .durationMinutes(r.getDurationMinutes())
            .durationFormatted(formatDuration(r.getDurationMinutes()))
            .status(r.getStatus())
            .faceVerified(r.isFaceVerified())
            .faceMatchScore(r.getFaceMatchScore())
            .timeValid(r.isTimeValid())
            .checkInSelfieUrl(r.getCheckInSelfiePath() != null
                ? "/api/admin/members/" + r.getMember().getMemberCode() + "/face"
                : null)
            .createdAt(r.getCreatedAt())
            .updatedAt(r.getUpdatedAt())
            .build();
    }
}
