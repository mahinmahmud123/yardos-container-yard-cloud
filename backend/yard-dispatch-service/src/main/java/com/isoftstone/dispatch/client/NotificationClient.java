package com.isoftstone.dispatch.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.notification.NotificationRequest;
import com.isoftstone.common.dto.notification.NotificationView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "yard-notification-service", configuration = NotificationFeignConfig.class)
public interface NotificationClient {

    @PostMapping("/api/notifications")
    Result<NotificationView> create(@RequestBody NotificationRequest request);

    @PostMapping("/api/notifications/admin/reset")
    Result<Map<String, Object>> reset();
}
