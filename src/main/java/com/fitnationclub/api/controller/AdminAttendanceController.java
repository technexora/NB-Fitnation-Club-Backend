package com.fitnationclub.api.controller;

import com.fitnationclub.api.dto.ApiResponse;
import com.fitnationclub.api.dto.AttendanceDtos;
import com.fitnationclub.api.service.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/attendance")
@RequiredArgsConstructor
@Tag(name = "Admin Attendance", description = "Attendance filtering, KPIs, and full history logs")
public class AdminAttendanceController {

    private final AttendanceService attendanceService;

    @GetMapping
    @Operation(summary = "Filter attendance: TODAY, YESTERDAY, THIS_WEEK, THIS_MONTH, CUSTOM")
    public ApiResponse<AttendanceDtos.AttendanceSummaryListResponse> getAttendance(
        @RequestParam(defaultValue = "TODAY") String filter,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false) String search
    ) {
        return ApiResponse.ok(attendanceService.getAdminAttendance(filter, date, search));
    }

    @GetMapping("/history")
    @Operation(summary = "Get complete attendance history ordered newest first")
    public ApiResponse<List<AttendanceDtos.AttendanceRecordResponse>> history() {
        return ApiResponse.ok(attendanceService.getAttendanceHistory());
    }
}
