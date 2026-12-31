package com.fitnationclub.api.controller;

import com.fitnationclub.api.dto.ApiResponse;
import com.fitnationclub.api.dto.ReportDtos;
import com.fitnationclub.api.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Tag(name = "Admin Reports", description = "Daily / Weekly / Monthly analytics and PDF / Excel export")
public class AdminReportController {

    private final ReportService reportService;

    @GetMapping
    @Operation(summary = "Generate attendance report: DAILY, WEEKLY, or MONTHLY")
    public ApiResponse<ReportDtos.ReportResponse> getReport(
        @RequestParam(defaultValue = "WEEKLY") String period
    ) {
        return ApiResponse.ok(reportService.generateReport(period));
    }

    @GetMapping("/export/pdf")
    @Operation(summary = "Download attendance report as PDF")
    public ResponseEntity<byte[]> exportPdf(@RequestParam(defaultValue = "WEEKLY") String period) {
        byte[] pdf = reportService.exportPdf(period);
        String fileName = "fit-nation-" + period.toLowerCase() + "-report.pdf";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
            .contentType(MediaType.APPLICATION_PDF)
            .body(pdf);
    }

    @GetMapping("/export/excel")
    @Operation(summary = "Download attendance report as Excel (.xlsx)")
    public ResponseEntity<byte[]> exportExcel(@RequestParam(defaultValue = "WEEKLY") String period) {
        byte[] excel = reportService.exportExcel(period);
        String fileName = "fit-nation-" + period.toLowerCase() + "-report.xlsx";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(excel);
    }
}
