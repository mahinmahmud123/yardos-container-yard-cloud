package com.isoftstone.agent.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * Runtime settings refreshed from the Nacos data-id
 * yard-ai-agent-service.yaml. The API key is read from the environment only.
 */
@Data
@Component
@RefreshScope
public class AgentRuntimeConfig {

    @Value("${yard.agent.llm.base-url:https://api.groq.com/openai/v1}")
    private String llmBaseUrl;

    @Value("${yard.agent.llm.model:openai/gpt-oss-120b}")
    private String llmModel;

    @Value("${yard.agent.llm.timeout-seconds:15}")
    private int llmTimeoutSeconds;

    @Value("${yard.agent.llm.api-key:${YARD_LLM_API_KEY:}}")
    private String llmApiKey;

    @Value("${yard.agent.max-steps:5}")
    private int maxSteps;

    @Value("${yard.agent.sentinel-qps:5}")
    private double sentinelQps;

    @Value("${yard.agent.min-clearance:1.2}")
    private double minClearance;

    @Value("${yard.agent.default-distance-km:25.0}")
    private double defaultDistanceKm;

    public boolean llmConfigured() {
        return llmApiKey != null && !llmApiKey.isBlank();
    }
}
