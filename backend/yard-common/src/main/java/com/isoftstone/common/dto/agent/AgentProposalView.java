package com.isoftstone.common.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentProposalView implements Serializable {
    private String proposalNo;
    private String containerNo;
    private String driverCode;
    private String driverName;
    private String destination;
    private String consignee;
    private BigDecimal distanceKm;
    private String priority;
    private Double requiredClearance;
    private BigDecimal estimatedCharge;
    private String currency;
    private String status;
    private String mode;
    private String driverReasonKey;
    private Map<String, Object> driverReasonArgs;
    private Map<String, Object> chargeBreakdown;
    private String orderNo;
    private LocalDateTime createdAt;
    private LocalDateTime decidedAt;
}
