package com.fitnationclub.api.repository;

import com.fitnationclub.api.entity.WhatsAppReminderLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface WhatsAppReminderLogRepository extends JpaRepository<WhatsAppReminderLog, Long> {
    boolean existsByMemberIdAndReminderDateAndStatus(Long memberId, LocalDate reminderDate, String status);

    Optional<WhatsAppReminderLog> findTopByMemberIdAndReminderDateOrderByCreatedAtDesc(
        Long memberId,
        LocalDate reminderDate
    );
}
