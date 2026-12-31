package com.fitnationclub.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(
    name = "whatsapp_reminder_logs",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_wa_member_date", columnNames = {"member_id", "reminder_date"})
    }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WhatsAppReminderLog extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "reminder_date", nullable = false)
    private LocalDate reminderDate;

    @Column(name = "days_remaining", nullable = false)
    private long daysRemaining;

    @Column(name = "phone", nullable = false, length = 30)
    private String phone;

    @Column(name = "message", nullable = false, length = 600)
    private String message;

    @Column(name = "status", nullable = false, length = 30)
    private String status; // SENT, FAILED, NOT_CONFIGURED

    @Column(name = "provider_response", length = 500)
    private String providerResponse;
}
