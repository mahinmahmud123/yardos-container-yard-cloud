package com.isoftstone.agent.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.audit.AuditEventRequest;
import com.isoftstone.common.dto.audit.AuditEventView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "yard-audit-service", configuration = AuditFeignConfig.class)
public interface AuditClient {

    @PostMapping("/api/audit/events")
    Result<AuditEventView> record(@RequestBody AuditEventRequest request);

    @GetMapping("/api/audit/events")
    Result<List<Map<String, Object>>> recent(@RequestParam("limit") int limit);
}
