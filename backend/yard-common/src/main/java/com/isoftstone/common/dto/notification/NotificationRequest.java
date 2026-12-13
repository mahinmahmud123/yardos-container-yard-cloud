package com.isoftstone.common.dto.notification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A notification is stored as a message code plus parameters, never as a
 * rendered sentence. The notification service renders it in the reader's
 * language when the bell is opened.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequest {

    @NotBlank
    @Size(max = 96)
    private String code;

    @Builder.Default
    private Map<String, String> params = new LinkedHashMap<>();

    @Size(max = 32)
    private String targetRole;

    @Size(max = 32)
    private String entityType;

    @Size(max = 64)
    private String entityId;

    @Size(max = 64)
    private String actor;
}
