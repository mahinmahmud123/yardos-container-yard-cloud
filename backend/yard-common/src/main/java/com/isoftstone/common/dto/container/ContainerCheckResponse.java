package com.isoftstone.common.dto.container;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContainerCheckResponse implements Serializable {
    private boolean allowed;
    private String reason;
    private String reasonCode;
    private ContainerView container;
    private Double requiredClearance;
    private Integer weightMarginKg;
    private Integer instancePort;
    private String checkedAt;
}
