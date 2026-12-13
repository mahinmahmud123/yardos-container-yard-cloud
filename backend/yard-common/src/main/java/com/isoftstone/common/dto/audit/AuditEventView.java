package com.isoftstone.common.dto.audit;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditEventView {

    private Long id;
    private String eventNo;
    private String actor;
    private String action;
    private String entityType;
    private String entityId;
    private String result;
    private String detail;
    private String source;
    private Integer instancePort;
    private LocalDateTime createdAt;
}
