package com.fitnationclub.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

public final class ReportDtos {

    private ReportDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReportResponse {
        private String period; // DAILY, WEEKLY, MONTHLY
        private long presentTotal;
        private long absentTotal;
        private double attendancePercentage;
        private List<DashboardDtos.ChartPointResponse> chartPoints;
    }
}
