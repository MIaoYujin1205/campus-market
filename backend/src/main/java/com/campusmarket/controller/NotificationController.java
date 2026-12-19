package com.campusmarket.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.common.PageResult;
import com.campusmarket.dto.NotificationDtos.NotificationView;
import com.campusmarket.dto.NotificationDtos.ReadAllView;
import com.campusmarket.dto.NotificationDtos.UnreadCountView;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.NotificationService;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<PageResult<NotificationView>> list(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                                          @RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "20") long size,
                                                          @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(notificationService.list(principal.id(), unreadOnly, page, size));
    }

    @GetMapping("/unread-count")
    public ApiResponse<UnreadCountView> unreadCount(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new UnreadCountView(notificationService.unreadCount(principal.id())));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<NotificationView> markRead(@PathVariable Long id,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(notificationService.markRead(principal.id(), id));
    }

    @PostMapping("/read-all")
    public ApiResponse<ReadAllView> markAllRead(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new ReadAllView(notificationService.markAllRead(principal.id())));
    }
}
