package com.isoftstone.common.dto.billing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingChargeView implements Serializable {
    private Long id;
    private String chargeNo;
    private String orderNo;
    private String containerNo;
    private String driverCode;
    private BigDecimal distanceKm;
    private Integer weightKg;
    private BigDecimal baseFee;
    private BigDecimal distanceFee;
    private BigDecimal weightSurcharge;
    private BigDecimal totalAmount;
    private String currency;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime paidAt;
    private LocalDateTime voidedAt;
    private String voidReason;
    private Integer instancePort;
}
