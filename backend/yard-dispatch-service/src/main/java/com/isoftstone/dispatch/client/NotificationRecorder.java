package com.isoftstone.dispatch.client;

import com.isoftstone.common.dto.notification.NotificationRequest;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;

/**
 * Fire-and-forget notification writer. Storing a bell entry is a side effect:
 * any failure is logged and swallowed so dispatch never fails because of it.
 */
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
                    .actor(actor == null || actor.isBlank() ? currentActor() : actor)
                    .build());
        } catch (Exception ex) {
            log.warn("Notification {} for {} {} was not stored: {}", code, entityType, entityId, ex.toString());
        }
    }

    private String currentActor() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            HttpServletRequest request = servletAttributes.getRequest();
            String actor = request.getHeader("X-User-Name");
            if (actor != null && !actor.isBlank()) {
                return actor;
            }
        }
        return "system";
    }
}
