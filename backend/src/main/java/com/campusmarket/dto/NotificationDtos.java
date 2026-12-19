package com.campusmarket.dto;

import java.time.LocalDateTime;

import com.campusmarket.domain.NotificationType;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationView(
            Long id,
            NotificationType type,
            String title,
            String content,
            String link,
            LocalDateTime readAt,
            LocalDateTime createdAt) {
    }

    public record UnreadCountView(long count) {
    }

    public record ReadAllView(int updated) {
    }
}
