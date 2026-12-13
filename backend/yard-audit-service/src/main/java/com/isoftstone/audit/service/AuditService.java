package com.isoftstone.audit.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.isoftstone.audit.config.InstanceInfo;
import com.isoftstone.audit.domain.AuditEvent;
import com.isoftstone.audit.mapper.AuditEventMapper;
import com.isoftstone.common.dto.audit.AuditEventRequest;
import com.isoftstone.common.dto.audit.AuditEventView;
import com.isoftstone.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final DateTimeFormatter EVENT_TS = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final AtomicInteger SEQUENCE = new AtomicInteger(100);

    private final AuditEventMapper eventMapper;
    private final InstanceInfo instanceInfo;

    @Value("${yard.audit.max-limit:200}")
    private int maxLimit;

    @Transactional
    public AuditEventView record(AuditEventRequest request) {
        if (request == null) {
            throw BizException.badRequest("Audit event body is required");
        }
        String action = normalize(request.getAction());
        if (action == null) {
            throw BizException.badRequest("Audit action is required");
        }
        LocalDateTime now = LocalDateTime.now();
        AuditEvent event = new AuditEvent();
        event.setEventNo("AE-" + now.format(EVENT_TS) + "-"
                + SEQUENCE.updateAndGet(i -> i >= 9999 ? 100 : i + 1));
        event.setActor(trim(request.getActor(), "system", 64));
        event.setAction(action);
        event.setEntityType(trim(request.getEntityType(), null, 32));
        event.setEntityId(trim(request.getEntityId(), null, 64));
        event.setResult(trim(normalize(request.getResult()), "SUCCESS", 16));
        event.setDetail(trim(request.getDetail(), null, 500));
        event.setSource(trim(request.getSource(), "unknown", 64));
        event.setInstancePort(instanceInfo.getPort());
        event.setCreatedAt(now);
        eventMapper.insert(event);
        log.info("Audit {} {} {} {} by {} on port {}", event.getEventNo(), action,
                event.getEntityType(), event.getEntityId(), event.getActor(), instanceInfo.getPort());
        return toView(event);
    }

    public List<AuditEventView> recent(int limit, String action, String entityType, String actor) {
        int size = Math.min(Math.max(limit, 1), Math.max(maxLimit, 1));
        LambdaQueryWrapper<AuditEvent> wrapper = new LambdaQueryWrapper<>();
        if (action != null && !action.isBlank()) {
            wrapper.eq(AuditEvent::getAction, action.trim().toUpperCase(Locale.ROOT));
        }
        if (entityType != null && !entityType.isBlank()) {
            wrapper.eq(AuditEvent::getEntityType, entityType.trim().toUpperCase(Locale.ROOT));
        }
        if (actor != null && !actor.isBlank()) {
            wrapper.eq(AuditEvent::getActor, actor.trim());
        }
        wrapper.orderByDesc(AuditEvent::getId).last("LIMIT " + size);
        return eventMapper.selectList(wrapper).stream().map(this::toView).toList();
    }

    public Map<String, Object> stats() {
        List<AuditEvent> all = eventMapper.selectList(null);
        Map<String, Object> byAction = new LinkedHashMap<>();
        all.stream()
                .collect(java.util.stream.Collectors.groupingBy(AuditEvent::getAction,
                        java.util.stream.Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(entry -> byAction.put(entry.getKey(), entry.getValue()));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", all.size());
        data.put("today", all.stream().filter(e -> e.getCreatedAt() != null
                && e.getCreatedAt().toLocalDate().equals(LocalDateTime.now().toLocalDate())).count());
        data.put("failed", all.stream().filter(e -> !"SUCCESS".equals(e.getResult())).count());
        data.put("byAction", byAction);
        data.put("lastEventAt", all.stream().map(AuditEvent::getCreatedAt)
                .filter(java.util.Objects::nonNull).max(LocalDateTime::compareTo)
                .map(LocalDateTime::toString).orElse(null));
        data.put("instancePort", instanceInfo.getPort());
        data.put("generatedAt", LocalDateTime.now().toString());
        return data;
    }

    @Transactional
    public int resetDemoState() {
        int deleted = eventMapper.delete(null);
        seed();
        log.info("Reset audit trail: {} events deleted, seeds restored, port={}", deleted, instanceInfo.getPort());
        return deleted;
    }

    /**
     * The seed rows keep the Operations audit panel useful right after a demo
     * reset. They are inserted only when the table is empty.
     */
    private void seed() {
        if (eventMapper.selectCount(null) > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        insertSeed("AE-SEED-0001", "operator", "DISPATCH_CREATED", "ORDER", "DO-SEED-0001",
                "SUCCESS", "container=MSKU1234567; driver=DRV-1007", "yard-dispatch-service", now.minusMinutes(18));
        insertSeed("AE-SEED-0002", "operator", "BILLING_CHARGED", "CHARGE", "BC-SEED-0001",
                "SUCCESS", "order=DO-SEED-0001; total=458.00 CNY", "yard-billing-service", now.minusMinutes(17));
        insertSeed("AE-SEED-0003", "operator", "AGENT_CHAT", "PROPOSAL", "AP-SEED-0002",
                "SUCCESS", "mode=rule-based; tool=propose_dispatch", "yard-ai-agent-service", now.minusMinutes(5));
    }

    private void insertSeed(String eventNo, String actor, String action, String entityType,
                            String entityId, String result, String detail, String source, LocalDateTime at) {
        AuditEvent event = new AuditEvent();
        event.setEventNo(eventNo);
        event.setActor(actor);
        event.setAction(action);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setResult(result);
        event.setDetail(detail);
        event.setSource(source);
        event.setInstancePort(instanceInfo.getPort());
        event.setCreatedAt(at);
        eventMapper.insert(event);
    }

    private AuditEventView toView(AuditEvent event) {
        return AuditEventView.builder()
                .id(event.getId())
                .eventNo(event.getEventNo())
                .actor(event.getActor())
                .action(event.getAction())
                .entityType(event.getEntityType())
                .entityId(event.getEntityId())
                .result(event.getResult())
                .detail(event.getDetail())
                .source(event.getSource())
                .instancePort(event.getInstancePort())
                .createdAt(event.getCreatedAt())
                .build();
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private String trim(String value, String fallback, int max) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String text = value.trim();
        return text.length() <= max ? text : text.substring(0, max);
    }
}
