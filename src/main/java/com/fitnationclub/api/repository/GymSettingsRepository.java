package com.fitnationclub.api.repository;

import com.fitnationclub.api.entity.GymSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GymSettingsRepository extends JpaRepository<GymSettings, Long> {
    Optional<GymSettings> findFirstByOrderByIdAsc();
}
