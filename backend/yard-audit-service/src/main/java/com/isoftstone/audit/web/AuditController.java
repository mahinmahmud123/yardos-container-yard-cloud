package com.isoftstone.audit.web;

import com.isoftstone.audit.config.InstanceInfo;
import com.isoftstone.audit.service.AuditService;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.audit.AuditEventRequest;
import com.isoftstone.common.dto.audit.AuditEventView;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;
    private final InstanceInfo instanceInfo;

    @PostMapping("/events")
    public Result<AuditEventView> record(@Valid @RequestBody AuditEventRequest request) {
        return Result.success(auditService.record(request));
    }

    @GetMapping("/events")
    public Result<List<AuditEventView>> recent(@RequestParam(defaultValue = "20") int limit,
                                               @RequestParam(required = false) String action,
                                               @RequestParam(required = false) String entityType,
                                               @RequestParam(required = false) String actor) {
        return Result.success(auditService.recent(limit, action, entityType, actor));
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.success(auditService.stats());
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-audit-service");
        data.put("instanceId", instanceInfo.instanceId());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @PostMapping("/admin/reset")
    public Result<Map<String, Object>> reset() {
        int deleted = auditService.resetDemoState();
        return Result.success(Map.of("deletedEvents", deleted, "instancePort", instanceInfo.getPort()));
    }
}
