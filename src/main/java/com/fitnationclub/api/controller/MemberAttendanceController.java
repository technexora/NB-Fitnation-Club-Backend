package com.fitnationclub.api.controller;

import com.fitnationclub.api.dto.ApiResponse;
import com.fitnationclub.api.dto.AttendanceDtos;
import com.fitnationclub.api.dto.MemberDtos;
import com.fitnationclub.api.entity.Member;
import com.fitnationclub.api.security.UserPrincipal;
import com.fitnationclub.api.service.AttendanceService;
import com.fitnationclub.api.service.FileStorageService;
import com.fitnationclub.api.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/member")
@RequiredArgsConstructor
@Tag(name = "Member Attendance & Face", description = "Attendance-only APIs for Gym Members: check-in with face + time validity, check-out, profile & selfie")
public class MemberAttendanceController {

    private final MemberService memberService;
    private final AttendanceService attendanceService;
    private final FileStorageService fileStorageService;

    @GetMapping("/profile")
    @Operation(summary = "Get logged-in member profile and face registration status")
    public ApiResponse<MemberDtos.MemberResponse> profile(@AuthenticationPrincipal UserPrincipal principal) {
        Member member = memberService.findByUserId(principal.getId());
        return ApiResponse.ok(memberService.toMemberResponse(member));
    }

    @GetMapping("/attendance/today")
    @Operation(summary = "Get today's attendance state, live clock, time validity, and face status")
    public ApiResponse<AttendanceDtos.TodayMemberAttendanceResponse> today(
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        Member member = memberService.findByUserId(principal.getId());
        return ApiResponse.ok(attendanceService.getMemberToday(member));
    }

    @PostMapping(value = "/attendance/check-in", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Check in after on-device Google ML Kit face verification (no selfie image uploaded or saved)")
    public ApiResponse<AttendanceDtos.PunchResultResponse> checkInVerifiedJson(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestBody AttendanceDtos.VerifyCheckInRequest request
    ) {
        Member member = memberService.findByUserId(principal.getId());
        return ApiResponse.ok(
            "Punch-In Successful!",
            attendanceService.checkInClientVerified(
                member,
                request.isVerified(),
                request.getMatchScore()
            )
        );
    }

    @PostMapping(value = "/attendance/check-in", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Legacy multipart check-in (face verified on-device; selfie image is NOT saved)")
    public ApiResponse<AttendanceDtos.PunchResultResponse> checkInMultipart(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam(value = "selfie", required = false) MultipartFile selfie,
        @RequestParam(value = "verified", defaultValue = "false") boolean verified,
        @RequestParam(value = "matchScore", required = false) Double matchScore
    ) {
        Member member = memberService.findByUserId(principal.getId());
        return ApiResponse.ok(
            "Punch-In Successful!",
            attendanceService.checkInClientVerified(
                member,
                verified,
                matchScore
            )
        );
    }

    @PostMapping(value = "/attendance/check-in/base64", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Check in with base64 selfie JSON + optional embedding")
    public ApiResponse<AttendanceDtos.PunchResultResponse> checkInBase64(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestBody AttendanceDtos.Base64CheckInRequest request
    ) {
        Member member = memberService.findByUserId(principal.getId());
        byte[] bytes = fileStorageService.decodeBase64(request.getSelfieBase64());
        return ApiResponse.ok(
            "Punch-In Successful!",
            attendanceService.checkIn(member, bytes, "image/jpeg", request.getEmbedding())
        );
    }

    @PostMapping("/attendance/check-out")
    @Operation(summary = "Check out for today and calculate total gym duration")
    public ApiResponse<AttendanceDtos.PunchResultResponse> checkOut(
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        Member member = memberService.findByUserId(principal.getId());
        return ApiResponse.ok("Checked out successfully", attendanceService.checkOut(member));
    }

    @GetMapping("/attendance/today/selfie")
    @Operation(summary = "Fetch today's verified check-in selfie")
    public ResponseEntity<byte[]> todaySelfie(@AuthenticationPrincipal UserPrincipal principal) {
        Member member = memberService.findByUserId(principal.getId());
        byte[] bytes = attendanceService.getTodayCheckInSelfie(member);
        if (bytes.length == 0) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(bytes);
    }

    @GetMapping("/face")
    @Operation(summary = "View own registered face photo (read-only; managed by Admin)")
    public ResponseEntity<byte[]> getOwnFace(@AuthenticationPrincipal UserPrincipal principal) {
        Member member = memberService.findByUserId(principal.getId());
        MemberService.FaceBinary binary = memberService.getMemberFaceBinary(member.getMemberCode());
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(binary.contentType()))
            .body(binary.bytes());
    }
}
