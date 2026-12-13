package com.isoftstone.dispatch.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("dispatch_order")
public class DispatchOrder {

    @TableId(type = IdType.AUTO)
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
