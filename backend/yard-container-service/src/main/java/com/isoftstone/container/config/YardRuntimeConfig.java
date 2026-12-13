package com.isoftstone.container.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Nacos-backed runtime configuration. The proxy created by {@code @RefreshScope}
 * swaps the underlying values when Nacos publishes a change - no restart needed.
 */
@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "yard.config")
public class YardRuntimeConfig {
    private String message = "Container yard operating normally";
    private String announcement = "Gate 3 closes at 22:00 for scheduled crane maintenance.";
    private BigDecimal gateFee = new BigDecimal("48.00");
    private Double minClearance = 1.2;
    private Integer capacity = 1200;
    private Integer maxWeightKg = 34000;
}
