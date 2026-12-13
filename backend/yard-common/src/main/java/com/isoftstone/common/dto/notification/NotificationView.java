package com.isoftstone.common.dto.notification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationView {

    private Long id;
    private String code;
    private String message;
    private Map<String, String> params;
    private String targetRole;
    private boolean read;
    private String entityType;
    private String entityId;
    private String actor;
    private LocalDateTime createdAt;
    private String lang;
    private boolean fallback;
}
