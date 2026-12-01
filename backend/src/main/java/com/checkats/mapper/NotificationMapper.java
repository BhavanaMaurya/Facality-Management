package com.checkats.mapper;

import com.checkats.dto.response.NotificationResponse;
import com.checkats.entity.Notification;

public final class NotificationMapper {

    private NotificationMapper() {
    }

    public static NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getBody(),
                notification.getLink(),
                notification.getReadAt() != null,
                notification.getCreatedAt());
    }
}
