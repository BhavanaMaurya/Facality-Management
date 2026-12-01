package com.checkats.service;

import com.checkats.dto.response.CountResponse;
import com.checkats.dto.response.NotificationResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.entity.enums.NotificationType;
import com.checkats.security.AuthUser;
import org.springframework.data.domain.Pageable;

import java.util.Collection;

/**
 * In-app notifications. Stored and polled over REST for now; Phase 6 pushes them over WebSocket.
 * Every user can read only their own notifications, so no permission is needed.
 */
public interface NotificationService {

    void notify(Collection<Long> userIds, NotificationType type, String title, String body, String link);

    PageResponse<NotificationResponse> list(AuthUser actor, boolean unreadOnly, Pageable pageable);

    CountResponse unreadCount(AuthUser actor);

    NotificationResponse markRead(AuthUser actor, Long id);

    CountResponse markAllRead(AuthUser actor);
}
