package com.isoftstone.billing.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("billing_charge")
public class BillingCharge {

    @TableId(type = IdType.AUTO)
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
    private LocalDateTime updatedAt;
}
