package com.isoftstone.notification.client;

import com.isoftstone.common.dto.audit.AuditEventRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Fire-and-forget audit writer; failures are logged and swallowed. */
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
                    .actor("system")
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
}
