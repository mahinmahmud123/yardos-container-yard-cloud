package com.isoftstone.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isoftstone.common.dto.i18n.I18nMessageView;
import com.isoftstone.common.dto.notification.NotificationRequest;
import com.isoftstone.common.dto.notification.NotificationView;
import com.isoftstone.notification.client.AuditRecorder;
import com.isoftstone.notification.client.I18nClient;
import com.isoftstone.notification.config.InstanceInfo;
import com.isoftstone.notification.domain.Notification;
import com.isoftstone.notification.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    public static final String CODE_DISPATCH_CREATED = "NOTIFICATION_DISPATCH_CREATED";
    public static final String CODE_DISPATCH_CANCELLED = "NOTIFICATION_DISPATCH_CANCELLED";
    public static final String CODE_CUSTOMS_HOLD = "NOTIFICATION_CUSTOMS_HOLD";
    public static final String CODE_BILLING_CHARGED = "NOTIFICATION_BILLING_CHARGED";

    private static final Map<String, String> DEFAULT_ROLES = Map.of(
            CODE_DISPATCH_CREATED, "OPERATOR",
            CODE_DISPATCH_CANCELLED, "OPERATOR",
            CODE_CUSTOMS_HOLD, "SUPERVISOR",
            CODE_BILLING_CHARGED, "ADMIN"
    );

    private static final TypeReference<Map<String, String>> PARAM_TYPE = new TypeReference<>() {
    };

    private final NotificationMapper notificationMapper;
    private final I18nClient i18nClient;
    private final ObjectMapper objectMapper;
    private final InstanceInfo instanceInfo;
    private final AuditRecorder auditRecorder;

    @Transactional
    public NotificationView create(NotificationRequest request) {
        Notification row = new Notification();
        row.setMessageCode(request.getCode().trim().toUpperCase(Locale.ROOT));
        row.setParamsJson(writeParams(request.getParams()));
        row.setTargetRole(resolveRole(row.getMessageCode(), request.getTargetRole()));
        row.setEntityType(request.getEntityType());
        row.setEntityId(request.getEntityId());
        row.setActor(request.getActor() == null || request.getActor().isBlank() ? "system" : request.getActor());
        row.setReadFlag(false);
        row.setCreatedAt(LocalDateTime.now());
        notificationMapper.insert(row);
        auditRecorder.record("NOTIFICATION_CREATED", "NOTIFICATION", String.valueOf(row.getId()), "SUCCESS",
                "code=" + row.getMessageCode() + "; role=" + row.getTargetRole());
        log.info("Notification {} stored: code={}, role={}, entity={}, port={}", row.getId(),
                row.getMessageCode(), row.getTargetRole(), row.getEntityId(), instanceInfo.getPort());
        return toView(row, Map.of(), "en", false);
    }

    public List<NotificationView> list(String role, boolean unreadOnly, int limit, String acceptLanguage) {
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<>();
        if (role != null && !role.isBlank()) {
            wrapper.eq(Notification::getTargetRole, role.trim().toUpperCase(Locale.ROOT));
        }
        if (unreadOnly) {
            wrapper.eq(Notification::getReadFlag, false);
        }
        wrapper.orderByDesc(Notification::getCreatedAt)
                .last("LIMIT " + Math.max(1, Math.min(limit, 100)));
        List<Notification> rows = notificationMapper.selectList(wrapper);
        return render(rows, acceptLanguage);
    }

    public long unreadCount(String role) {
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<Notification>()
                .eq(Notification::getReadFlag, false);
        if (role != null && !role.isBlank()) {
            wrapper.eq(Notification::getTargetRole, role.trim().toUpperCase(Locale.ROOT));
        }
        return notificationMapper.selectCount(wrapper);
    }

    @Transactional
    public NotificationView markRead(long id, String acceptLanguage) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getId, id)
                .set(Notification::getReadFlag, true));
        Notification row = notificationMapper.selectById(id);
        if (row == null) {
            return null;
        }
        return render(List.of(row), acceptLanguage).get(0);
    }

    @Transactional
    public int markAllRead(String role) {
        LambdaUpdateWrapper<Notification> wrapper = new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getReadFlag, false)
                .set(Notification::getReadFlag, true);
        if (role != null && !role.isBlank()) {
            wrapper.eq(Notification::getTargetRole, role.trim().toUpperCase(Locale.ROOT));
        }
        return notificationMapper.update(null, wrapper);
    }

    public Map<String, Object> stats() {
        List<Notification> all = notificationMapper.selectList(null);
        Map<String, Long> byCode = new LinkedHashMap<>();
        for (Notification row : all) {
            byCode.merge(row.getMessageCode(), 1L, Long::sum);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", all.size());
        data.put("unread", all.stream().filter(row -> !Boolean.TRUE.equals(row.getReadFlag())).count());
        data.put("byCode", byCode);
        data.put("instancePort", instanceInfo.getPort());
        data.put("generatedAt", LocalDateTime.now().toString());
        return data;
    }

    public int resetDemoState() {
        return notificationMapper.delete(null);
    }

    private List<NotificationView> render(List<Notification> rows, String acceptLanguage) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<String> codes = new LinkedHashSet<>();
        rows.forEach(row -> codes.add(row.getMessageCode()));
        String requested = resolveLanguage(acceptLanguage);
        Map<String, I18nMessageView> templates = loadTemplates(requested, codes);
        List<NotificationView> out = new ArrayList<>(rows.size());
        for (Notification row : rows) {
            I18nMessageView template = templates.get(row.getMessageCode());
            Map<String, String> params = readParams(row.getParamsJson());
            String lang = template == null ? requested : template.getLang();
            boolean fallback = template != null && template.isFallback();
            String message = template == null
                    ? row.getMessageCode()
                    : substitute(template.getTemplate(), params);
            out.add(toView(row, params, lang, fallback, message));
        }
        return out;
    }

    /**
     * One i18n round-trip per list call. When the i18n service is down the
     * notification is still returned, showing its code and parameters.
     */
    private Map<String, I18nMessageView> loadTemplates(String lang, Set<String> codes) {
        Map<String, I18nMessageView> templates = new LinkedHashMap<>();
        try {
            com.isoftstone.common.api.Result<List<I18nMessageView>> result =
                    i18nClient.messages(lang, String.join(",", codes));
            if (result != null && result.getData() != null) {
                result.getData().forEach(view -> templates.put(view.getCode(), view));
            }
        } catch (Exception ex) {
            log.warn("i18n service unavailable for notifications; returning message codes: {}", ex.toString());
        }
        return templates;
    }

    private String substitute(String template, Map<String, String> params) {
        String out = template;
        for (Map.Entry<String, String> entry : params.entrySet()) {
            out = out.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return out;
    }

    private NotificationView toView(Notification row, Map<String, String> params, String lang,
                                    boolean fallback) {
        return toView(row, params, lang, fallback, row.getMessageCode());
    }

    private NotificationView toView(Notification row, Map<String, String> params, String lang,
                                    boolean fallback, String message) {
        return NotificationView.builder()
                .id(row.getId())
                .code(row.getMessageCode())
                .params(params)
                .message(message)
                .targetRole(row.getTargetRole())
                .read(Boolean.TRUE.equals(row.getReadFlag()))
                .entityType(row.getEntityType())
                .entityId(row.getEntityId())
                .actor(row.getActor())
                .createdAt(row.getCreatedAt())
                .lang(lang)
                .fallback(fallback)
                .build();
    }

    private String resolveRole(String code, String requestedRole) {
        if (requestedRole != null && !requestedRole.isBlank()) {
            return requestedRole.trim().toUpperCase(Locale.ROOT);
        }
        return DEFAULT_ROLES.getOrDefault(code, "OPERATOR");
    }

    private String resolveLanguage(String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return "en";
        }
        String first = acceptLanguage.split(",")[0];
        int semicolon = first.indexOf(';');
        String lang = semicolon > 0 ? first.substring(0, semicolon) : first;
        return lang.trim().isEmpty() ? "en" : lang.trim();
    }

    private String writeParams(Map<String, String> params) {
        try {
            return objectMapper.writeValueAsString(params == null ? Map.of() : params);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private Map<String, String> readParams(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, PARAM_TYPE);
        } catch (Exception ex) {
            return Map.of();
        }
    }
}
