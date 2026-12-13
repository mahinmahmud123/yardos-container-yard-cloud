package com.isoftstone.agent.client;

import com.isoftstone.common.dto.audit.AuditEventRequest;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Fire-and-forget audit writer. The audit trail is a best-effort step: any
 * failure is logged and swallowed so an agent answer is never failed by it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditRecorder {

    private final AuditClient auditClient;

    @Value("${yard.checks.audit.enabled:true}")
    private boolean enabled;

    @Value("${spring.application.name:unknown}")
    private String source;

    public void record(String action, String entityType, String entityId, String result, String detail) {
        if (!enabled) {
            return;
        }
        try {
            auditClient.record(AuditEventRequest.builder()
                    .actor(currentActor())
                    .action(action)
                    .entityType(entityType)
                    .entityId(entityId)
                    .result(result)
                    .detail(detail)
                    .source(source)
                    .build());
        } catch (Exception ex) {
            log.warn("Audit event {} for {} {} was not stored: {}", action, entityType, entityId, ex.toString());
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
