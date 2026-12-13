package com.isoftstone.common.dto.container;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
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
public class ContainerCreateRequest implements Serializable {
    @NotBlank(message = "is required")
    private String containerNo;

    @NotBlank(message = "is required")
    private String size;

    private String type;

    @NotNull(message = "is required")
    @Positive(message = "must be positive")
    private Integer weightKg;

    @NotNull(message = "is required")
    @Positive(message = "must be positive")
    private Integer maxWeightKg;

    @NotBlank(message = "is required")
    private String yardBay;

    private String owner;
    private String cargoDescription;
    private String sealNo;
    private String bookingNo;

    @DecimalMin(value = "0.0", message = "must be >= 0")
    private BigDecimal clearanceMeters;
}
