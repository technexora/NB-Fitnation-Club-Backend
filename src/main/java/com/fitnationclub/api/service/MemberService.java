package com.fitnationclub.api.service;

import com.fitnationclub.api.dto.AttendanceDtos;
import com.fitnationclub.api.dto.MemberDtos;
import com.fitnationclub.api.entity.AttendanceRecord;
import com.fitnationclub.api.entity.AttendanceStatus;
import com.fitnationclub.api.entity.Member;
import com.fitnationclub.api.entity.MemberFace;
import com.fitnationclub.api.entity.MemberStatus;
import com.fitnationclub.api.entity.NotificationType;
import com.fitnationclub.api.entity.Role;
import com.fitnationclub.api.entity.User;
import com.fitnationclub.api.exception.ApiException;
import com.fitnationclub.api.exception.ResourceNotFoundException;
import com.fitnationclub.api.repository.AttendanceRecordRepository;
import com.fitnationclub.api.repository.MemberFaceRepository;
import com.fitnationclub.api.repository.MemberRepository;
import com.fitnationclub.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MemberService {

    private static final Set<AttendanceStatus> PRESENT_STATUSES = Set.of(
        AttendanceStatus.PRESENT,
        AttendanceStatus.CHECKED_IN,
        AttendanceStatus.CHECKED_OUT
    );

    private static final DateTimeFormatter VALIDITY_DATE_FMT =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final MemberFaceRepository memberFaceRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final GymSettingsService settingsService;

    @Transactional(readOnly = true)
    public List<MemberDtos.MemberResponse> listMembers(String search, MemberStatus status) {
        return memberRepository.searchMembers(search, status)
            .stream()
            .map(this::toMemberResponse)
            .toList();
    }

    public String generateNextMemberCode() {
        int maxNum = 1000;
        for (String code : memberRepository.findAllMemberCodes()) {
            String[] parts = code.split("-");
            if (parts.length == 2) {
                try {
                    int n = Integer.parseInt(parts[1]);
                    if (n > maxNum) maxNum = n;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return "FNC-" + (maxNum + 1);
    }

    @Transactional
    public MemberDtos.MemberResponse createMember(MemberDtos.CreateMemberRequest req) {
        if (userRepository.existsByUsernameIgnoreCase(req.getUsername().trim())) {
            throw ApiException.conflict("USERNAME_EXISTS", "Username is already taken.");
        }

        String memberCode = (req.getMemberCode() == null || req.getMemberCode().isBlank())
            ? generateNextMemberCode()
            : req.getMemberCode().trim().toUpperCase();

        if (memberRepository.existsByMemberCodeIgnoreCase(memberCode)) {
            throw ApiException.conflict("MEMBER_CODE_EXISTS", "Member ID " + memberCode + " already exists.");
        }

        MemberStatus status = req.getStatus() != null ? req.getStatus() : MemberStatus.ACTIVE;

        String cleanEmail = req.getEmail() == null ? "" : req.getEmail().trim();

        User user = User.builder()
            .username(req.getUsername().trim())
            .passwordHash(passwordEncoder.encode(req.getPassword()))
            .role(Role.USER)
            .displayName(req.getFullName().trim())
            .email(cleanEmail)
            .phone(req.getPhone().trim())
            .enabled(status == MemberStatus.ACTIVE)
            .build();
        user = userRepository.save(user);

        Member member = Member.builder()
            .memberCode(memberCode)
            .user(user)
            .fullName(req.getFullName().trim())
            .phone(req.getPhone().trim())
            .email(cleanEmail)
            .joiningDate(req.getJoiningDate())
            .validityDate(req.getValidityDate())
            .status(status)
            .build();
        member = memberRepository.save(member);

        if (req.getFacePhotoBase64() != null && !req.getFacePhotoBase64().isBlank()) {
            FileStorageService.StoredFile stored =
                fileStorageService.saveFacePhotoBase64(memberCode, req.getFacePhotoBase64());
            saveFaceEntity(member, stored, Role.ADMIN, req.getFaceEmbedding());
        }

        notificationService.create(
            "New Member Added",
            member.getFullName() + " joined FIT NATION CLUB.",
            NotificationType.MEMBER
        );
        notificationService.syncExpiryNotificationForMember(
            member,
            settingsService.todayLocalDate(),
            ZoneId.of(settingsService.getOrCreateEntity().getTimezone())
        );

        return toMemberResponse(member);
    }

    @Transactional(readOnly = true)
    public MemberDtos.MemberDetailsResponse getMemberDetails(String memberCode) {
        Member member = findByCode(memberCode);
        LocalDate now = LocalDate.now();
        LocalDate monthStart = now.withDayOfMonth(1);

        long presentThisMonth = attendanceRepository.countByMemberIdAndStatusInAndAttendanceDateBetween(
            member.getId(), PRESENT_STATUSES, monthStart, now
        );
        long daysElapsed = Math.max(1, now.getDayOfMonth());
        long absentThisMonth = Math.max(0, daysElapsed - presentThisMonth);
        long totalVisits = attendanceRepository.countByMemberIdAndStatusIn(member.getId(), PRESENT_STATUSES);
        Double avg = attendanceRepository.avgDurationMinutesForMember(member.getId());
        double rate = (presentThisMonth * 100.0) / daysElapsed;

        List<AttendanceRecord> recent = attendanceRepository.findRecentByMemberId(member.getId())
            .stream()
            .limit(10)
            .toList();

        return MemberDtos.MemberDetailsResponse.builder()
            .member(toMemberResponse(member))
            .daysPresentThisMonth(presentThisMonth)
            .daysAbsentThisMonth(absentThisMonth)
            .totalVisits(totalVisits)
            .avgWorkoutMinutes(avg != null ? (int) Math.round(avg) : 0)
            .attendanceRate(Math.round(rate * 10.0) / 10.0)
            .lastCheckIn(recent.isEmpty() ? null : recent.get(0).getCheckInTime())
            .recentLogs(recent.stream().map(AttendanceService::toRecordResponse).toList())
            .build();
    }

    @Transactional
    public MemberDtos.MemberResponse updateMember(String memberCode, MemberDtos.UpdateMemberRequest req) {
        Member member = findByCode(memberCode);
        User user = member.getUser();

        if (!user.getUsername().equalsIgnoreCase(req.getUsername().trim())
            && userRepository.existsByUsernameIgnoreCase(req.getUsername().trim())) {
            throw ApiException.conflict("USERNAME_EXISTS", "Username is already taken.");
        }

        String cleanEmail = req.getEmail() == null ? "" : req.getEmail().trim();
        member.setFullName(req.getFullName().trim());
        member.setPhone(req.getPhone().trim());
        member.setEmail(cleanEmail);
        member.setJoiningDate(req.getJoiningDate());
        member.setValidityDate(req.getValidityDate());
        member.setStatus(req.getStatus());

        user.setUsername(req.getUsername().trim());
        user.setDisplayName(req.getFullName().trim());
        user.setEmail(cleanEmail);
        user.setPhone(req.getPhone().trim());
        user.setEnabled(req.getStatus() == MemberStatus.ACTIVE);
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        }

        userRepository.save(user);
        member = memberRepository.save(member);
        notificationService.syncExpiryNotificationForMember(
            member,
            settingsService.todayLocalDate(),
            ZoneId.of(settingsService.getOrCreateEntity().getTimezone())
        );
        return toMemberResponse(member);
    }

    @Transactional
    public MemberDtos.MemberResponse updateStatus(String memberCode, MemberStatus status) {
        Member member = findByCode(memberCode);
        member.setStatus(status);
        member.getUser().setEnabled(status == MemberStatus.ACTIVE);
        userRepository.save(member.getUser());
        return toMemberResponse(memberRepository.save(member));
    }

    @Transactional
    public void deleteMember(String memberCode) {
        Member member = findByCode(memberCode);
        if (member.getFace() != null) {
            fileStorageService.deleteQuietly(member.getFace().getImagePath());
        }
        memberRepository.delete(member);
    }

    @Transactional
    public AttendanceDtos.FaceUploadResponse uploadMemberFace(
        String memberCode,
        MultipartFile file,
        Role actorRole,
        String faceEmbeddingJson
    ) {
        Member member = findByCode(memberCode);
        FileStorageService.StoredFile stored = fileStorageService.saveFacePhoto(member.getMemberCode(), file);
        MemberFace saved = saveFaceEntity(member, stored, actorRole, faceEmbeddingJson);

        return AttendanceDtos.FaceUploadResponse.builder()
            .memberCode(member.getMemberCode())
            .faceRegistered(true)
            .faceImageUrl("/api/admin/members/" + member.getMemberCode() + "/face")
            .fileSize(saved.getFileSize())
            .contentType(saved.getContentType())
            .updatedAt(saved.getUpdatedAt())
            .build();
    }

    @Transactional
    public void removeMemberFace(String memberCode) {
        Member member = findByCode(memberCode);
        memberFaceRepository.findByMemberId(member.getId()).ifPresent(face -> {
            fileStorageService.deleteQuietly(face.getImagePath());
            memberFaceRepository.delete(face);
            member.setFace(null);
        });
    }

    public FaceBinary getMemberFaceBinary(String memberCode) {
        MemberFace face = memberFaceRepository.findByMemberMemberCodeIgnoreCase(memberCode)
            .orElseThrow(() -> new ResourceNotFoundException("No face photo registered for " + memberCode));
        byte[] bytes = fileStorageService.readFile(face.getImagePath());
        if (bytes.length == 0) {
            throw new ResourceNotFoundException("Face photo file missing for " + memberCode);
        }
        return new FaceBinary(bytes, face.getContentType());
    }

    public Member findByCode(String memberCode) {
        return memberRepository.findWithUserByMemberCode(memberCode.trim())
            .orElseThrow(() -> new ResourceNotFoundException("Member not found: " + memberCode));
    }

    public Member findByUserId(Long userId) {
        return memberRepository.findWithUserByUserId(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Member profile not found for current user."));
    }

    private MemberFace saveFaceEntity(
        Member member,
        FileStorageService.StoredFile stored,
        Role actorRole,
        String faceEmbeddingJson
    ) {
        MemberFace face = memberFaceRepository.findByMemberId(member.getId()).orElse(null);
        if (face != null) {
            fileStorageService.deleteQuietly(face.getImagePath());
            face.setImagePath(stored.relativePath());
            face.setContentType(stored.contentType());
            face.setFileSize(stored.size());
            face.setRegisteredByRole(actorRole);
            face.setFaceEmbedding(faceEmbeddingJson);
        } else {
            face = MemberFace.builder()
                .member(member)
                .imagePath(stored.relativePath())
                .contentType(stored.contentType())
                .fileSize(stored.size())
                .registeredByRole(actorRole)
                .faceEmbedding(faceEmbeddingJson)
                .build();
        }
        MemberFace saved = memberFaceRepository.save(face);
        member.setFace(saved);
        return saved;
    }

    public MemberDtos.MemberResponse toMemberResponse(Member m) {
        boolean hasFace = memberFaceRepository.existsByMemberId(m.getId());
        ValidityInfo validity = computeValidity(
            m.getFullName(),
            m.getValidityDate(),
            settingsService.todayLocalDate()
        );
        return MemberDtos.MemberResponse.builder()
            .id(m.getId())
            .memberCode(m.getMemberCode())
            .fullName(m.getFullName())
            .phone(m.getPhone())
            .email(m.getEmail())
            .joiningDate(m.getJoiningDate())
            .validityDate(m.getValidityDate())
            .daysUntilExpiry(validity.daysUntilExpiry())
            .membershipExpired(validity.expired())
            .expiringSoon(validity.expiringSoon())
            .username(m.getUser().getUsername())
            .status(m.getStatus())
            .faceRegistered(hasFace)
            .faceImageUrl(hasFace ? "/api/admin/members/" + m.getMemberCode() + "/face" : null)
            .createdAt(m.getCreatedAt())
            .updatedAt(m.getUpdatedAt())
            .build();
    }

    public static ValidityInfo computeValidity(LocalDate validityDate, LocalDate today) {
        return computeValidity(null, validityDate, today);
    }

    public static ValidityInfo computeValidity(String fullName, LocalDate validityDate, LocalDate today) {
        if (validityDate == null) {
            return new ValidityInfo(null, false, false, "");
        }
        long daysLeft = ChronoUnit.DAYS.between(today, validityDate);
        String formatted = validityDate.format(VALIDITY_DATE_FMT);
        String greeting = (fullName != null && !fullName.isBlank())
            ? "Dear " + fullName.trim() + ", your gym membership "
            : "Your gym membership ";
        if (daysLeft < 0) {
            return new ValidityInfo(
                daysLeft,
                true,
                false,
                "Your account is blocked. Please pay the membership fee."
            );
        }
        if (daysLeft <= 3) {
            String when = switch ((int) daysLeft) {
                case 0 -> "expires today";
                case 1 -> "expires tomorrow";
                default -> "expires in " + daysLeft + " days";
            };
            return new ValidityInfo(
                daysLeft,
                false,
                true,
                greeting + when + ". Please renew your membership.\nValidity Date: " + formatted
            );
        }
        return new ValidityInfo(daysLeft, false, false, "");
    }

    public record ValidityInfo(Long daysUntilExpiry, boolean expired, boolean expiringSoon, String message) {}

    public record FaceBinary(byte[] bytes, String contentType) {}
}
