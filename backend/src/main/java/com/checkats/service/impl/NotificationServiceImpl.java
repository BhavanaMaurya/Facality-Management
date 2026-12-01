package com.checkats.service.impl;

import com.checkats.dto.response.CountResponse;
import com.checkats.dto.response.NotificationResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.entity.Notification;
import com.checkats.entity.enums.NotificationType;
import com.checkats.exception.ApiException;
import com.checkats.mapper.NotificationMapper;
import com.checkats.repository.NotificationRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;

    @Override
    public void notify(Collection<Long> userIds, NotificationType type, String title, String body, String link) {
        for (Long userId : new LinkedHashSet<>(userIds)) {
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setType(type);
            notification.setTitle(title);
            notification.setBody(body);
            notification.setLink(link);
            notificationRepository.save(notification);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(AuthUser actor, boolean unreadOnly, Pageable pageable) {
        return PageResponse.of((unreadOnly
                ? notificationRepository.findByUserIdAndReadAtIsNull(actor.id(), pageable)
                : notificationRepository.findByUserId(actor.id(), pageable))
                .map(NotificationMapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public CountResponse unreadCount(AuthUser actor) {
        return new CountResponse(notificationRepository.countByUserIdAndReadAtIsNull(actor.id()));
    }

    @Override
    public NotificationResponse markRead(AuthUser actor, Long id) {
        Notification notification = notificationRepository.findByIdAndUserId(id, actor.id())
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
        }
        return NotificationMapper.toResponse(notification);
    }

    @Override
    public CountResponse markAllRead(AuthUser actor) {
        return new CountResponse(notificationRepository.markAllRead(actor.id(), Instant.now()));
    }
}
