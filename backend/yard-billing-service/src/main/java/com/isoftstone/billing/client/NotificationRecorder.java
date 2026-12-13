package com.isoftstone.billing.client;

import com.isoftstone.common.dto.notification.NotificationRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Fire-and-forget notification writer; failures are logged and swallowed. */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationRecorder {

    private final NotificationClient notificationClient;

    @Value("${yard.checks.notifications.enabled:true}")
    private boolean enabled;

    public void record(String code, Map<String, String> params, String targetRole,
                       String entityType, String entityId, String actor) {
        if (!enabled) {
            return;
        }
        try {
            notificationClient.create(NotificationRequest.builder()
                    .code(code)
                    .params(params)
                    .targetRole(targetRole)
                    .entityType(entityType)
                    .entityId(entityId)
                    .actor(actor == null || actor.isBlank() ? "system" : actor)
                    .build());
        } catch (Exception ex) {
            log.warn("Notification {} for {} {} was not stored: {}", code, entityType, entityId, ex.toString());
        }
    }
}
