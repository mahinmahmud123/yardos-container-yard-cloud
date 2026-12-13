package com.isoftstone.common.dto.audit;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditEventRequest {

    @Size(max = 64)
    private String actor;

    @NotBlank
    @Size(max = 48)
    private String action;

    @Size(max = 32)
    private String entityType;

    @Size(max = 64)
    private String entityId;

    @Size(max = 16)
    private String result;

    @Size(max = 500)
    private String detail;

    @Size(max = 64)
    private String source;
}
