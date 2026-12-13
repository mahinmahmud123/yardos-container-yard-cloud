package com.isoftstone.common.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentToolTrace implements Serializable {
    private String tool;
    private String status;
    private String detail;
    private long ms;
}
