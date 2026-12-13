package com.isoftstone.common.dto.dispatch;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
public class DispatchRequest implements Serializable {
    @NotBlank(message = "is required")
    private String containerNo;

    @NotBlank(message = "is required")
    private String driverCode;

    @NotBlank(message = "is required")
    private String destination;

    @NotBlank(message = "is required")
    private String consignee;

    @DecimalMin(value = "0.1", message = "must be >= 0.1 km")
    private BigDecimal distanceKm;

    private String priority;

    private String bookingNo;

    private String remarks;

    @DecimalMin(value = "0.1", message = "must be >= 0.1 m")
    private Double requiredClearance;
}
