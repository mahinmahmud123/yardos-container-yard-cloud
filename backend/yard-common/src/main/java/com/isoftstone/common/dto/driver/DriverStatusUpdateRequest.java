package com.isoftstone.common.dto.driver;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DriverStatusUpdateRequest {
    @NotBlank(message = "is required")
    private String targetStatus;

    private String remarks;
}
