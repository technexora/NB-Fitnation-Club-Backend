package com.fitnationclub.api.service;

import com.fitnationclub.api.dto.DashboardDtos;
import com.fitnationclub.api.dto.ReportDtos;
import com.fitnationclub.api.entity.AttendanceRecord;
import com.fitnationclub.api.repository.AttendanceRecordRepository;
import com.fitnationclub.api.repository.MemberRepository;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final AttendanceRecordRepository attendanceRepository;
    private final MemberRepository memberRepository;
    private final GymSettingsService settingsService;

    public ReportDtos.ReportResponse generateReport(String period) {
        String normalized = period == null ? "WEEKLY" : period.trim().toUpperCase();
        LocalDate today = settingsService.todayLocalDate();
        long totalMembers = memberRepository.count();

        List<DashboardDtos.ChartPointResponse> points = new ArrayList<>();
        long presentTotal = 0;
        long absentTotal = 0;

        switch (normalized) {
            case "DAILY" -> {
                List<AttendanceRecord> todayRecords = attendanceRepository.findByAttendanceDateBetween(today, today);
                int[] buckets = {6, 8, 10, 12, 16, 18, 20};
                String[] labels = {"6AM", "8AM", "10AM", "12PM", "4PM", "6PM", "8PM"};
                ZoneId zone = settingsService.safeZone(settingsService.getOrCreateEntity().getTimezone());
                for (int i = 0; i < buckets.length; i++) {
                    int hStart = buckets[i];
                    long count = todayRecords.stream()
                        .filter(r -> r.getCheckInTime() != null)
                        .filter(r -> {
                            int h = ZonedDateTime.ofInstant(r.getCheckInTime(), zone).getHour();
                            return h >= hStart && h < hStart + 2;
                        }).count();
                    long absent = Math.max(0, totalMembers - count);
                    points.add(DashboardDtos.ChartPointResponse.builder()
                        .label(labels[i])
                        .present(count)
                        .absent(absent)
                        .percentage(totalMembers == 0 ? 0 : Math.round((count * 1000.0) / totalMembers) / 10.0)
                        .build());
                }
                presentTotal = attendanceRepository.countByAttendanceDateAndStatusIn(
                    today, AttendanceService.PRESENT_STATUSES
                );
                absentTotal = Math.max(0, totalMembers - presentTotal);
            }
            case "MONTHLY" -> {
                for (int w = 3; w >= 0; w--) {
                    LocalDate end = today.minusDays(w * 7L);
                    LocalDate start = end.minusDays(6);
                    long p = attendanceRepository.countByAttendanceDateBetweenAndStatusIn(
                        start, end, AttendanceService.PRESENT_STATUSES
                    );
                    long expected = totalMembers * 7L;
                    long a = Math.max(0, expected - p);
                    presentTotal += p;
                    absentTotal += a;
                    points.add(DashboardDtos.ChartPointResponse.builder()
                        .label("Wk " + (4 - w))
                        .present(p)
                        .absent(a)
                        .percentage(expected == 0 ? 0 : Math.round((p * 1000.0) / expected) / 10.0)
                        .build());
                }
            }
            default -> {
                for (int i = 6; i >= 0; i--) {
                    LocalDate day = today.minusDays(i);
                    long p = attendanceRepository.countByAttendanceDateAndStatusIn(
                        day, AttendanceService.PRESENT_STATUSES
                    );
                    long a = Math.max(0, totalMembers - p);
                    presentTotal += p;
                    absentTotal += a;
                    points.add(DashboardDtos.ChartPointResponse.builder()
                        .label(day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH))
                        .present(p)
                        .absent(a)
                        .percentage(totalMembers == 0 ? 0 : Math.round((p * 1000.0) / totalMembers) / 10.0)
                        .build());
                }
            }
        }

        long combined = presentTotal + absentTotal;
        double pct = combined == 0 ? 0 : (presentTotal * 100.0) / combined;

        return ReportDtos.ReportResponse.builder()
            .period(normalized)
            .presentTotal(presentTotal)
            .absentTotal(absentTotal)
            .attendancePercentage(Math.round(pct * 10.0) / 10.0)
            .chartPoints(points)
            .build();
    }

    public byte[] exportPdf(String period) {
        ReportDtos.ReportResponse report = generateReport(period);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document();
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, Color.BLACK);
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 11, Color.DARK_GRAY);

            Paragraph title = new Paragraph("FIT NATION CLUB - " + report.getPeriod() + " Attendance Report", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            doc.add(title);

            Paragraph summary = new Paragraph(
                "Present: " + report.getPresentTotal()
                    + "   |   Absent: " + report.getAbsentTotal()
                    + "   |   Attendance: " + report.getAttendancePercentage() + "%",
                subFont
            );
            summary.setAlignment(Element.ALIGN_CENTER);
            summary.setSpacingAfter(18);
            doc.add(summary);

            PdfPTable table = new PdfPTable(4);
            table.setWidthPercentage(100);
            for (String header : new String[]{"Period", "Present", "Absent", "Percentage"}) {
                PdfPCell cell = new PdfPCell(new Phrase(header));
                cell.setBackgroundColor(new Color(255, 193, 7));
                cell.setPadding(8);
                table.addCell(cell);
            }
            for (DashboardDtos.ChartPointResponse p : report.getChartPoints()) {
                table.addCell(p.getLabel());
                table.addCell(String.valueOf(p.getPresent()));
                table.addCell(String.valueOf(p.getAbsent()));
                table.addCell(p.getPercentage() + "%");
            }
            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to export PDF report", ex);
        }
    }

    public byte[] exportExcel(String period) {
        ReportDtos.ReportResponse report = generateReport(period);
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Attendance Report");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Period");
            header.createCell(1).setCellValue("Present");
            header.createCell(2).setCellValue("Absent");
            header.createCell(3).setCellValue("Percentage");

            int rowIdx = 1;
            for (DashboardDtos.ChartPointResponse p : report.getChartPoints()) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(p.getLabel());
                row.createCell(1).setCellValue(p.getPresent());
                row.createCell(2).setCellValue(p.getAbsent());
                row.createCell(3).setCellValue(p.getPercentage());
            }

            Row totalRow = sheet.createRow(rowIdx + 1);
            totalRow.createCell(0).setCellValue("TOTAL");
            totalRow.createCell(1).setCellValue(report.getPresentTotal());
            totalRow.createCell(2).setCellValue(report.getAbsentTotal());
            totalRow.createCell(3).setCellValue(report.getAttendancePercentage());

            for (int c = 0; c < 4; c++) sheet.autoSizeColumn(c);
            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to export Excel report", ex);
        }
    }
}
