package com.isoftstone.common.dto.billing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingStats implements Serializable {
    private long total;
    private long pending;
    private long paid;
    private long voided;
    private BigDecimal totalAmount;
    private BigDecimal pendingAmount;
    private BigDecimal paidAmount;
    private String currency;
    private Integer instancePort;
    private String generatedAt;
}
