package com.fitnationclub.api.controller;

import com.fitnationclub.api.dto.ApiResponse;
import com.fitnationclub.api.dto.AttendanceDtos;
import com.fitnationclub.api.dto.MemberDtos;
import com.fitnationclub.api.entity.MemberStatus;
import com.fitnationclub.api.entity.Role;
import com.fitnationclub.api.service.GymSettingsService;
import com.fitnationclub.api.service.MemberService;
import com.fitnationclub.api.service.WhatsAppReminderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/members")
@RequiredArgsConstructor
@Tag(name = "Admin Members", description = "CRUD member management + Face photo capture/upload/update")
public class AdminMemberController {

    private final MemberService memberService;
    private final WhatsAppReminderService whatsAppReminderService;
    private final GymSettingsService settingsService;

    @GetMapping
    @Operation(summary = "List / search members by name, ID, phone, email and status")
    public ApiResponse<List<MemberDtos.MemberResponse>> listMembers(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) MemberStatus status
    ) {
        return ApiResponse.ok(memberService.listMembers(search, status));
    }

    @GetMapping("/next-id")
    @Operation(summary = "Generate next unique Member ID (e.g., FNC-1013)")
    public ApiResponse<Map<String, String>> nextId() {
        return ApiResponse.ok(Map.of("memberCode", memberService.generateNextMemberCode()));
    }

    @PostMapping
    @Operation(summary = "Create a new member (supports optional base64 facePhotoBase64)")
    public ResponseEntity<ApiResponse<MemberDtos.MemberResponse>> createMember(
        @Valid @RequestBody MemberDtos.CreateMemberRequest request
    ) {
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.ok("Member created successfully", memberService.createMember(request)));
    }

    @GetMapping("/{memberCode}")
    @Operation(summary = "Get member details with attendance summary and recent logs")
    public ApiResponse<MemberDtos.MemberDetailsResponse> getDetails(@PathVariable String memberCode) {
        return ApiResponse.ok(memberService.getMemberDetails(memberCode));
    }

    @PutMapping("/{memberCode}")
    @Operation(summary = "Update member information, credentials, and account status")
    public ApiResponse<MemberDtos.MemberResponse> updateMember(
        @PathVariable String memberCode,
        @Valid @RequestBody MemberDtos.UpdateMemberRequest request
    ) {
        return ApiResponse.ok("Member updated successfully", memberService.updateMember(memberCode, request));
    }

    @PatchMapping("/{memberCode}/status")
    @Operation(summary = "Activate or deactivate a member account")
    public ApiResponse<MemberDtos.MemberResponse> updateStatus(
        @PathVariable String memberCode,
        @Valid @RequestBody MemberDtos.StatusUpdateRequest request
    ) {
        return ApiResponse.ok("Member status updated", memberService.updateStatus(memberCode, request.getStatus()));
    }

    @DeleteMapping("/{memberCode}")
    @Operation(summary = "Delete a member account and associated data")
    public ApiResponse<Void> deleteMember(@PathVariable String memberCode) {
        memberService.deleteMember(memberCode);
        return ApiResponse.ok("Member deleted", null);
    }

    @PostMapping(value = "/{memberCode}/face", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Capture / upload / update member's registered face photo and ML Kit embedding")
    public ApiResponse<AttendanceDtos.FaceUploadResponse> uploadFace(
        @PathVariable String memberCode,
        @RequestParam("file") MultipartFile file,
        @RequestParam(value = "embedding", required = false) String embedding
    ) {
        return ApiResponse.ok(
            "Member face photo registered successfully",
            memberService.uploadMemberFace(memberCode, file, Role.ADMIN, embedding)
        );
    }

    @GetMapping("/{memberCode}/face")
    @Operation(summary = "Fetch member's registered face photo bytes")
    public ResponseEntity<byte[]> getFace(@PathVariable String memberCode) {
        MemberService.FaceBinary binary = memberService.getMemberFaceBinary(memberCode);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(binary.contentType()))
            .body(binary.bytes());
    }

    @DeleteMapping("/{memberCode}/face")
    @Operation(summary = "Remove member's registered face photo")
    public ApiResponse<Void> deleteFace(@PathVariable String memberCode) {
        memberService.removeMemberFace(memberCode);
        return ApiResponse.ok("Member face photo removed", null);
    }

    @GetMapping("/{memberCode}/whatsapp-status")
    @Operation(summary = "Check automatic WhatsApp reminder scheduler status for a member")
    public ApiResponse<WhatsAppReminderService.StatusResponse> getWhatsAppStatus(
        @PathVariable String memberCode
    ) {
        var member = memberService.findByCode(memberCode);
        return ApiResponse.ok(whatsAppReminderService.getStatusForMember(member.getId()));
    }

    @PostMapping("/{memberCode}/whatsapp-reminder")
    @Operation(summary = "Send expiry reminder to member's WhatsApp (or return ready wa.me deep link)")
    public ApiResponse<WhatsAppReminderService.ReminderResult> sendWhatsAppReminder(
        @PathVariable String memberCode
    ) {
        var member = memberService.findByCode(memberCode);
        var result = whatsAppReminderService.sendForMember(member, settingsService.todayLocalDate());
        return ApiResponse.ok(result.info(), result);
    }

    @PostMapping("/whatsapp/send-reminders")
    @Operation(summary = "Run today's WhatsApp expiry reminder batch for all members expiring in 0-3 days")
    public ApiResponse<List<WhatsAppReminderService.ReminderResult>> sendDailyWhatsAppBatch() {
        var results = whatsAppReminderService.sendDailyBatch(settingsService.todayLocalDate());
        return ApiResponse.ok("Processed " + results.size() + " expiring member(s).", results);
    }
}
