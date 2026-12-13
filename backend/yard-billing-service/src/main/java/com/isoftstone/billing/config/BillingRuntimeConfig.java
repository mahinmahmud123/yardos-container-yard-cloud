package com.isoftstone.billing.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "yard.billing")
public class BillingRuntimeConfig {
    private BigDecimal baseFee = new BigDecimal("120.00");
    private BigDecimal perKm = new BigDecimal("8.50");
    private BigDecimal perKg = new BigDecimal("0.02");
    private String currency = "CNY";
}
