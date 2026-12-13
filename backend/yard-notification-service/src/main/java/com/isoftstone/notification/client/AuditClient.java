package com.isoftstone.notification.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.audit.AuditEventRequest;
import com.isoftstone.common.dto.audit.AuditEventView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "yard-audit-service", configuration = AuditFeignConfig.class)
public interface AuditClient {

    @PostMapping("/api/audit/events")
    Result<AuditEventView> record(@RequestBody AuditEventRequest request);
}
