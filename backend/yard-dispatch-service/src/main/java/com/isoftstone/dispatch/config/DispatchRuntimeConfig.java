package com.isoftstone.dispatch.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "yard.dispatch")
public class DispatchRuntimeConfig {
    private BigDecimal baseFee = new BigDecimal("220.00");
    private BigDecimal perKm = new BigDecimal("7.50");
    private BigDecimal prioritySurcharge = new BigDecimal("120.00");
    private BigDecimal defaultDistanceKm = new BigDecimal("25.0");
    private Double sentinelQps = 50.0;
    private String currency = "CNY";
}
