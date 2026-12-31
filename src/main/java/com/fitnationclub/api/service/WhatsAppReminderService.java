package com.fitnationclub.api.service;

import com.fitnationclub.api.config.AppProperties;
import com.fitnationclub.api.entity.Member;
import com.fitnationclub.api.entity.MemberStatus;
import com.fitnationclub.api.entity.NotificationType;
import com.fitnationclub.api.entity.WhatsAppReminderLog;
import com.fitnationclub.api.repository.MemberRepository;
import com.fitnationclub.api.repository.WhatsAppReminderLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds personalized daily WhatsApp expiry reminders (3 days, 2 days, tomorrow, today)
 * and sends them automatically via Meta WhatsApp Business Cloud API when configured.
 *
 * Also builds ready-to-open https://wa.me/... deep links so Admin can send reminders
 * directly from WhatsApp even before configuring Cloud API credentials.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WhatsAppReminderService {

    private static final DateTimeFormatter DISPLAY_DATE =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final AppProperties properties;
    private final MemberRepository memberRepository;
    private final WhatsAppReminderLogRepository logRepository;
    private final GymSettingsService settingsService;
    private final NotificationService notificationService;

    public boolean isCloudApiConfigured() {
        var wa = properties.getWhatsapp();
        return wa.isEnabled()
            && wa.getPhoneNumberId() != null && !wa.getPhoneNumberId().isBlank()
            && wa.getAccessToken() != null && !wa.getAccessToken().isBlank();
    }

    public String buildExpiryMessage(String fullName, LocalDate validityDate, LocalDate today) {
        if (validityDate == null) return "";
        long daysLeft = ChronoUnit.DAYS.between(today, validityDate);
        String dateText = validityDate.format(DISPLAY_DATE);
        String name = (fullName == null || fullName.isBlank()) ? "Member" : fullName.trim();

        if (daysLeft < 0) {
            return "Dear " + name + ", your gym membership expired on " + dateText
                + ". Your account is blocked. Please pay the membership fee to renew your membership.";
        }
        String when = switch ((int) daysLeft) {
            case 0 -> "today";
            case 1 -> "tomorrow";
            default -> "in " + daysLeft + " days";
        };
        return "Dear " + name + ", your gym membership expires " + when
            + ". Please renew your membership.\nValidity Date: " + dateText;
    }

    public String normalizePhone(String rawPhone) {
        if (rawPhone == null) return "";
        String digits = rawPhone.replaceAll("\\D", "");
        if (digits.isEmpty()) return "";
        if (digits.length() == 10) {
            return properties.getWhatsapp().getDefaultCountryCode() + digits;
        }
        return digits;
    }

    public String buildWaMeUrl(String rawPhone, String message) {
        String phone = normalizePhone(rawPhone);
        String encoded = URLEncoder.encode(message, StandardCharsets.UTF_8);
        return "https://wa.me/" + phone + "?text=" + encoded;
    }

    /**
     * Startup catch-up: if the server was offline at 09:00 AM IST, run today's
     * pending reminders automatically once the server starts (no duplicates).
     */
    @EventListener(ApplicationReadyEvent.class)
    public void runCatchUpOnStartup() {
        if (!isCloudApiConfigured()) {
            log.info("WhatsApp Auto-Scheduler registered (cron={}), waiting for Meta Cloud API credentials (app.whatsapp.enabled=true).",
                properties.getWhatsapp().getCron());
            return;
        }
        try {
            scheduledDailyReminders();
        } catch (Exception ex) {
            log.warn("WhatsApp startup catch-up skipped: {}", ex.getMessage());
        }
    }

    public StatusResponse getStatusForMember(Long memberId) {
        LocalDate today = settingsService.todayLocalDate();
        boolean configured = isCloudApiConfigured();
        String todayStatus = logRepository
            .findTopByMemberIdAndReminderDateOrderByCreatedAtDesc(memberId, today)
            .map(WhatsAppReminderLog::getStatus)
            .orElse(configured ? "SCHEDULED" : "NOT_CONFIGURED");
        return new StatusResponse(
            configured,
            properties.getWhatsapp().getCron(),
            todayStatus,
            configured
                ? "Auto reminder scheduled daily at 09:00 AM IST."
                : "Add Meta WhatsApp API keys in application.properties to enable automatic sending."
        );
    }

    @Scheduled(cron = "${app.whatsapp.cron:0 0 9 * * *}", zone = "${app.gym.timezone:Asia/Kolkata}")
    @Transactional
    public void scheduledDailyReminders() {
        LocalDate today = settingsService.todayLocalDate();
        int sent = 0;
        for (ReminderResult res : sendDailyBatch(today)) {
            if ("SENT".equals(res.status())) sent++;
        }
        log.info("Daily WhatsApp expiry reminder job completed. Sent={}", sent);
    }

    @Transactional
    public List<ReminderResult> sendDailyBatch(LocalDate today) {
        List<Member> members = memberRepository.findAll();
        List<ReminderResult> results = new ArrayList<>();
        for (Member member : members) {
            if (member.getStatus() != MemberStatus.ACTIVE || member.getValidityDate() == null) {
                continue;
            }
            long daysLeft = ChronoUnit.DAYS.between(today, member.getValidityDate());
            if (daysLeft < 0 || daysLeft > 3) {
                continue;
            }
            if (logRepository.existsByMemberIdAndReminderDateAndStatus(member.getId(), today, "SENT")) {
                continue;
            }
            results.add(sendForMember(member, today));
        }
        return results;
    }

    @Transactional
    public ReminderResult sendForMember(Member member, LocalDate today) {
        if (member.getValidityDate() == null) {
            return new ReminderResult(
                member.getMemberCode(),
                member.getFullName(),
                member.getPhone(),
                false,
                "NO_VALIDITY_DATE",
                "Validity date is not set for this member.",
                "",
                ""
            );
        }

        long daysLeft = ChronoUnit.DAYS.between(today, member.getValidityDate());
        String phone = normalizePhone(member.getPhone());
        String message = buildExpiryMessage(member.getFullName(), member.getValidityDate(), today);
        String waUrl = buildWaMeUrl(member.getPhone(), message);

        if (phone.isEmpty()) {
            return new ReminderResult(
                member.getMemberCode(),
                member.getFullName(),
                member.getPhone(),
                false,
                "INVALID_PHONE",
                "Member mobile number is invalid.",
                message,
                waUrl
            );
        }

        if (!isCloudApiConfigured()) {
            return new ReminderResult(
                member.getMemberCode(),
                member.getFullName(),
                phone,
                false,
                "NOT_CONFIGURED",
                "WhatsApp Cloud API is not configured yet. Opening WhatsApp directly instead.",
                message,
                waUrl
            );
        }

        try {
            var wa = properties.getWhatsapp();
            String endpoint = wa.getApiUrl().replaceAll("/+$", "")
                + "/" + wa.getPhoneNumberId() + "/messages";

            Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "to", phone,
                "type", "text",
                "text", Map.of("body", message)
            );

            String responseBody = RestClient.create()
                .post()
                .uri(endpoint)
                .header("Authorization", "Bearer " + wa.getAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);

            logRepository.save(WhatsAppReminderLog.builder()
                .member(member)
                .reminderDate(today)
                .daysRemaining(daysLeft)
                .phone(phone)
                .message(message)
                .status("SENT")
                .providerResponse(truncate(responseBody, 490))
                .build());

            notificationService.create(
                "WhatsApp Reminder Sent",
                "Expiry reminder sent to " + member.getFullName() + " on WhatsApp.",
                NotificationType.INFO
            );

            return new ReminderResult(
                member.getMemberCode(),
                member.getFullName(),
                phone,
                true,
                "SENT",
                "WhatsApp reminder sent successfully!",
                message,
                waUrl
            );
        } catch (Exception ex) {
            log.warn("Failed to send WhatsApp reminder to {}: {}", phone, ex.getMessage());
            return new ReminderResult(
                member.getMemberCode(),
                member.getFullName(),
                phone,
                false,
                "FAILED",
                "WhatsApp API error: " + ex.getMessage(),
                message,
                waUrl
            );
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    public record StatusResponse(
        boolean autoEnabled,
        String cron,
        String todayStatus,
        String info
    ) {}

    public record ReminderResult(
        String memberCode,
        String memberName,
        String phone,
        boolean sent,
        String status,
        String info,
        String message,
        String whatsappUrl
    ) {}
}
