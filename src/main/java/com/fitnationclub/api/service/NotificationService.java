package com.fitnationclub.api.service;

import com.fitnationclub.api.dto.DashboardDtos;
import com.fitnationclub.api.entity.Member;
import com.fitnationclub.api.entity.MemberStatus;
import com.fitnationclub.api.entity.Notification;
import com.fitnationclub.api.entity.NotificationType;
import com.fitnationclub.api.exception.ResourceNotFoundException;
import com.fitnationclub.api.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final DateTimeFormatter DISPLAY_DATE =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final NotificationRepository repository;

    @Transactional
    public Notification create(String title, String message, NotificationType type) {
        return repository.save(Notification.builder()
            .title(title)
            .message(message)
            .type(type)
            .read(false)
            .build());
    }

    @Transactional
    public void syncExpiryNotificationForMember(Member member, LocalDate today, ZoneId zone) {
        if (member.getStatus() != MemberStatus.ACTIVE || member.getValidityDate() == null) {
            return;
        }
        long daysLeft = ChronoUnit.DAYS.between(today, member.getValidityDate());
        String dateText = member.getValidityDate().format(DISPLAY_DATE);
        Instant startOfToday = today.atStartOfDay(zone).toInstant();

        String title;
        String message;
        if (daysLeft < 0) {
            title = "Membership Expired";
            message = "Dear " + member.getFullName() + ", your gym membership expired on "
                + dateText + ". Account is blocked until membership fee is paid.";
        } else if (daysLeft <= 3) {
            String whenText = switch ((int) daysLeft) {
                case 0 -> "today";
                case 1 -> "tomorrow";
                default -> "in " + daysLeft + " days";
            };
            title = "Membership Expiring Soon";
            message = "Dear " + member.getFullName() + ", your gym membership expires "
                + whenText + ". Please renew your membership. Validity Date: " + dateText;
        } else {
            return;
        }

        if (!repository.existsByTitleAndMessageAndCreatedAtAfter(title, message, startOfToday)) {
            create(title, message, NotificationType.ALERT);
        }
    }

    @Transactional
    public void syncExpiryNotifications(List<Member> members, LocalDate today, ZoneId zone) {
        for (Member m : members) {
            syncExpiryNotificationForMember(m, today, zone);
        }
    }

    public List<DashboardDtos.NotificationResponse> listRecent() {
        return repository.findTop30ByOrderByCreatedAtDesc()
            .stream()
            .map(n -> DashboardDtos.NotificationResponse.builder()
                .id(n.getId())
                .title(n.getTitle())
                .message(n.getMessage())
                .type(n.getType().name())
                .read(n.isRead())
                .createdAt(n.getCreatedAt())
                .updatedAt(n.getUpdatedAt())
                .build())
            .toList();
    }

    @Transactional
    public void markAsRead(Long id) {
        Notification notification = repository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        notification.setRead(true);
        repository.save(notification);
    }
}
