package com.fitnationclub.api.repository;

import com.fitnationclub.api.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop30ByOrderByCreatedAtDesc();

    boolean existsByTitleAndMessageAndCreatedAtAfter(String title, String message, Instant after);
}
