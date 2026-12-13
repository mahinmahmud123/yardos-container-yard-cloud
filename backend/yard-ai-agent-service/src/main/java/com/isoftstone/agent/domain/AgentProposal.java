package com.isoftstone.agent.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("agent_proposal")
public class AgentProposal {

    @TableId(type = IdType.AUTO)
    private Long id;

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
    private String orderNo;
    private LocalDateTime createdAt;
    private LocalDateTime decidedAt;
}
