package com.isoftstone.dispatch.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * Per-step orchestration switches. The Nacos data-id
 * yard-dispatch-service.yaml can flip these without a restart.
 */
@Data
@Component
@RefreshScope
public class CheckFlags {

    @Value("${yard.checks.customs.enabled:true}")
    private boolean customsEnabled;

    @Value("${yard.checks.audit.enabled:true}")
    private boolean auditEnabled;
}
