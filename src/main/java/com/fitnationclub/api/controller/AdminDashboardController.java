package com.fitnationclub.api.controller;

import com.fitnationclub.api.dto.ApiResponse;
import com.fitnationclub.api.dto.DashboardDtos;
import com.fitnationclub.api.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@Tag(name = "Admin Dashboard", description = "Admin KPIs, weekly chart, and recent attendance activity")
public class AdminDashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    @Operation(summary = "Get full Admin Dashboard summary KPIs, weekly chart, and recent activity")
    public ApiResponse<DashboardDtos.DashboardSummaryResponse> summary() {
        return ApiResponse.ok(dashboardService.getSummary());
    }

    @GetMapping("/weekly-chart")
    @Operation(summary = "Get 7-day attendance bar chart data")
    public ApiResponse<List<DashboardDtos.ChartPointResponse>> weeklyChart() {
        return ApiResponse.ok(dashboardService.getWeeklyChart());
    }
}
