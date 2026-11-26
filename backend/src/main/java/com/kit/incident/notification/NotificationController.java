package com.kit.incident.notification;

import com.kit.incident.incident.dto.PageResponse;
import com.kit.incident.notification.dto.NotificationResponse;
import com.kit.incident.security.CustomUserDetails;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public PageResponse<NotificationResponse> list(
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return notificationService.listMyNotifications(principal.getId(), pageable);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal CustomUserDetails principal) {
        return Map.of("unreadCount", notificationService.countUnread(principal.getId()));
    }

    @PostMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable UUID id,
                                         @AuthenticationPrincipal CustomUserDetails principal) {
        return notificationService.markAsRead(id, principal.getId());
    }

    @PostMapping("/read-all")
    public Map<String, Integer> markAllRead(@AuthenticationPrincipal CustomUserDetails principal) {
        return Map.of("markedRead", notificationService.markAllAsRead(principal.getId()));
    }
}
