package com.fitnationclub.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;

@Entity
@Table(name = "gym_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GymSettings extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Builder.Default
    @Column(name = "club_name", nullable = false, length = 120)
    private String clubName = "FIT NATION CLUB";

    @Builder.Default
    @Column(name = "open_time", nullable = false)
    private LocalTime openTime = LocalTime.of(0, 0);

    @Builder.Default
    @Column(name = "close_time", nullable = false)
    private LocalTime closeTime = LocalTime.of(23, 59);

    @Builder.Default
    @Column(name = "face_match_threshold", nullable = false)
    private Double faceMatchThreshold = 75.0;

    @Builder.Default
    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone = "Asia/Kolkata";
}
