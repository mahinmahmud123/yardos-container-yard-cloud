package com.isoftstone.common.dto.agent;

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
public class AgentConfirmRequest implements Serializable {
    @NotBlank(message = "is required")
    private String proposalNo;

    @NotBlank(message = "is required")
    private String decision;
}
