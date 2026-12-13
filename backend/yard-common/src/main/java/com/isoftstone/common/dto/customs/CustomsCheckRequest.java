package com.isoftstone.common.dto.customs;

import jakarta.validation.constraints.DecimalMin;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomsCheckRequest implements Serializable {

    @DecimalMin(value = "0.1", message = "must be >= 0.1")
    private Double requiredClearance;

    private String destination;
    private String requiredYardZone;
}
