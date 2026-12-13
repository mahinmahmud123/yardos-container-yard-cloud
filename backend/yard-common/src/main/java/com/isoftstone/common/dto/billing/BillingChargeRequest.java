package com.isoftstone.common.dto.billing;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class BillingChargeRequest implements Serializable {

    @NotBlank
    private String orderNo;

    @NotBlank
    private String containerNo;

    @NotBlank
    private String driverCode;

    @NotNull
    private BigDecimal distanceKm;

    private Integer weightKg;
    private String priority;
}
