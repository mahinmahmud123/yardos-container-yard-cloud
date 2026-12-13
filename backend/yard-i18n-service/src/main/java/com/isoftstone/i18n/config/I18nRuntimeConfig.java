package com.isoftstone.i18n.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * Runtime settings refreshed from the Nacos data-id
 * yard-i18n-service.yaml. The API key is read from the environment only.
 */
@Data
@Component
@RefreshScope
public class I18nRuntimeConfig {

    @Value("${yard.i18n.llm.base-url:https://api.groq.com/openai/v1}")
    private String llmBaseUrl;

    @Value("${yard.i18n.llm.model:openai/gpt-oss-120b}")
    private String llmModel;

    @Value("${yard.i18n.llm.timeout-seconds:10}")
    private int llmTimeoutSeconds;

    @Value("${yard.i18n.llm.api-key:${YARD_LLM_API_KEY:}}")
    private String llmApiKey;

    @Value("${yard.i18n.sentinel-qps:10}")
    private double sentinelQps;

    public boolean llmConfigured() {
        return llmApiKey != null && !llmApiKey.isBlank();
    }
}
