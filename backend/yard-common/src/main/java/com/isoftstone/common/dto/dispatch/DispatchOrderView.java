package com.isoftstone.common.dto.dispatch;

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
public class DispatchOrderView implements Serializable {
    private Long id;
    private String orderNo;
    private String containerNo;
    private String driverCode;
    private String truckPlate;
    private String destination;
    private String consignee;
    private String priority;
    private String status;
    private BigDecimal distanceKm;
    private BigDecimal fee;
    private BigDecimal baseFee;
    private BigDecimal distanceFee;
    private BigDecimal prioritySurcharge;
    private String createdBy;
    private String remarks;
    private Integer containerServicePort;
    private Integer driverServicePort;
    private LocalDateTime createdAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
    private LocalDateTime updatedAt;
    private String cancelReason;
}
