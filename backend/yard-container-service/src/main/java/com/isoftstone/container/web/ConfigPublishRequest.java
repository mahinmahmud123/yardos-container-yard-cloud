package com.isoftstone.container.web;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ConfigPublishRequest {
    private String message;
    private String announcement;
    private BigDecimal gateFee;
    private Double minClearance;
    private Integer capacity;
}
