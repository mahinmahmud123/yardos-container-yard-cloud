package com.isoftstone.common.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentChatResponse implements Serializable {
    private String reply;
    private String replyKey;
    private Map<String, Object> replyArgs;
    private String mode;
    private String assist;
    private String language;
    private List<AgentToolTrace> tools;
    private AgentProposalView proposal;
    private long elapsedMs;
    private Integer instancePort;
}
