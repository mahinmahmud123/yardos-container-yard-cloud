package com.isoftstone.common.dto.container;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContainerStatusUpdateRequest implements Serializable {
    @NotBlank(message = "is required")
    private String targetStatus;

    /** Optional optimistic guard: the transition only succeeds if the current status matches. */
    private String expectedStatus;

    private String yardBay;
    private String remarks;
}
