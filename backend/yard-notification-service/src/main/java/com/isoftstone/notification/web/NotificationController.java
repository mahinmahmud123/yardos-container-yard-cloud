package com.isoftstone.notification.web;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.notification.NotificationRequest;
import com.isoftstone.common.dto.notification.NotificationView;
import com.isoftstone.notification.config.InstanceInfo;
import com.isoftstone.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final InstanceInfo instanceInfo;

    @PostMapping
    public Result<NotificationView> create(@Valid @RequestBody NotificationRequest request) {
        return Result.success(notificationService.create(request));
    }

    @GetMapping
    public Result<List<NotificationView>> list(@RequestParam(required = false) String role,
                                               @RequestParam(defaultValue = "false") boolean unreadOnly,
                                               @RequestParam(defaultValue = "20") int limit,
                                               @RequestHeader(value = "Accept-Language", required = false) String acceptLanguage) {
        return Result.success(notificationService.list(role, unreadOnly, limit, acceptLanguage));
    }

    @GetMapping("/unread-count")
    public Result<Map<String, Object>> unreadCount(@RequestParam(required = false) String role) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("unread", notificationService.unreadCount(role));
        data.put("role", role == null ? "ALL" : role.toUpperCase());
        return Result.success(data);
    }

    @PostMapping("/{id}/read")
    public Result<NotificationView> markRead(@PathVariable long id,
                                             @RequestHeader(value = "Accept-Language", required = false) String acceptLanguage) {
        return Result.success(notificationService.markRead(id, acceptLanguage));
    }

    @PostMapping("/read-all")
    public Result<Map<String, Object>> markAllRead(@RequestParam(required = false) String role) {
        int updated = notificationService.markAllRead(role);
        return Result.success(Map.of("updated", updated, "instancePort", instanceInfo.getPort()));
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.success(notificationService.stats());
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-notification-service");
        data.put("instanceId", instanceInfo.instanceId());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @PostMapping("/admin/reset")
    public Result<Map<String, Object>> reset() {
        int deleted = notificationService.resetDemoState();
        return Result.success(Map.of("deletedNotifications", deleted, "instancePort", instanceInfo.getPort()));
    }
}
