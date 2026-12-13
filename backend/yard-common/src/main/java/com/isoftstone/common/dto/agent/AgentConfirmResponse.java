package com.isoftstone.common.dto.agent;

import com.isoftstone.common.dto.dispatch.DispatchResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentConfirmResponse implements Serializable {
    private String proposalNo;
    private String decision;
    private String status;
    private String orderNo;
    private String message;
    private DispatchResult dispatch;
}
