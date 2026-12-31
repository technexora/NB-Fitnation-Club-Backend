package com.fitnationclub.api.service;

import com.fitnationclub.api.dto.DashboardDtos;
import com.fitnationclub.api.entity.GymSettings;
import com.fitnationclub.api.entity.MemberStatus;
import com.fitnationclub.api.repository.AttendanceRecordRepository;
import com.fitnationclub.api.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final MemberRepository memberRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final GymSettingsService settingsService;
    private final NotificationService notificationService;

    @Transactional
    public DashboardDtos.DashboardSummaryResponse getSummary() {
        LocalDate today = settingsService.todayLocalDate();
        GymSettings settings = settingsService.getOrCreateEntity();
        notificationService.syncExpiryNotifications(
            memberRepository.findAll(),
            today,
            ZoneId.of(settings.getTimezone())
        );

        long totalMembers = memberRepository.count();
        long activeMembers = memberRepository.countByStatus(MemberStatus.ACTIVE);
        long inactiveMembers = totalMembers - activeMembers;
        long presentToday = attendanceRepository.countByAttendanceDateAndStatusIn(
            today, AttendanceService.PRESENT_STATUSES
        );
        long absentToday = Math.max(0, totalMembers - presentToday);
        double pct = totalMembers == 0 ? 0.0 : (presentToday * 100.0) / totalMembers;

        List<DashboardDtos.ChartPointResponse> weekly = buildWeeklyChart(today, totalMembers);

        var recent = attendanceRepository.findRecentActiveActivity()
            .stream()
            .limit(5)
            .map(AttendanceService::toRecordResponse)
            .toList();

        return DashboardDtos.DashboardSummaryResponse.builder()
            .date(today)
            .totalMembers(totalMembers)
            .activeMembers(activeMembers)
            .inactiveMembers(inactiveMembers)
            .todayPresent(presentToday)
            .todayAbsent(absentToday)
            .attendancePercentage(Math.round(pct * 10.0) / 10.0)
            .gymHoursLabel(settingsService.formatHoursLabel(settings))
            .weeklyChart(weekly)
            .recentActivity(recent)
            .build();
    }

    public List<DashboardDtos.ChartPointResponse> getWeeklyChart() {
        return buildWeeklyChart(settingsService.todayLocalDate(), memberRepository.count());
    }

    private List<DashboardDtos.ChartPointResponse> buildWeeklyChart(LocalDate today, long totalMembers) {
        List<DashboardDtos.ChartPointResponse> points = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long present = attendanceRepository.countByAttendanceDateAndStatusIn(
                day, AttendanceService.PRESENT_STATUSES
            );
            long absent = Math.max(0, totalMembers - present);
            double pct = totalMembers == 0 ? 0.0 : (present * 100.0) / totalMembers;
            String label = day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            points.add(DashboardDtos.ChartPointResponse.builder()
                .label(label)
                .present(present)
                .absent(absent)
                .percentage(Math.round(pct * 10.0) / 10.0)
                .build());
        }
        return points;
    }
}
