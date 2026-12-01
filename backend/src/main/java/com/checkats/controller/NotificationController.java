package com.checkats.controller;

import com.checkats.dto.response.CountResponse;
import com.checkats.dto.response.NotificationResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.security.AuthUser;
import com.checkats.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public PageResponse<NotificationResponse> list(@AuthenticationPrincipal AuthUser actor,
                                                   @RequestParam(defaultValue = "false") boolean unreadOnly,
                                                   @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC)
                                                   Pageable pageable) {
        return notificationService.list(actor, unreadOnly, pageable);
    }

    @GetMapping("/unread-count")
    public CountResponse unreadCount(@AuthenticationPrincipal AuthUser actor) {
        return notificationService.unreadCount(actor);
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        return notificationService.markRead(actor, id);
    }

    @PostMapping("/read-all")
    public CountResponse markAllRead(@AuthenticationPrincipal AuthUser actor) {
        return notificationService.markAllRead(actor);
    }
}
