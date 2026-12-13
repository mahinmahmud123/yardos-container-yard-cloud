package com.isoftstone.container.web;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigSnapshot {
    private String message;
    private String announcement;
    private BigDecimal gateFee;
    private Double minClearance;
    private Integer capacity;
    private Integer maxWeightKg;
    private Integer instancePort;
    private String instanceId;
    private String source;
    private String refreshedAt;
}
