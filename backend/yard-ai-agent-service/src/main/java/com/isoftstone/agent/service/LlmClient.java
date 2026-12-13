package com.isoftstone.agent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isoftstone.agent.config.AgentRuntimeConfig;
import com.isoftstone.common.dto.agent.AgentToolView;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.net.ssl.SSLHandshakeException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Minimal OpenAI-compatible chat client. It asks the model to pick one tool and
 * to return JSON only. No Spring AI or other framework is involved, and the key
 * is read from the environment, never from source.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LlmClient {

    private static final int INITIAL_MAX_TOKENS = 300;
    private static final int MAX_TOKENS_CAP = 900;
    private static final int MAX_RETRIES = 2;
    private static final long RETRY_BACKOFF_MS = 300;

    private final AgentRuntimeConfig runtimeConfig;
    private final ObjectMapper objectMapper;
    private volatile HttpClient httpClient;

    @Data
    public static class Plan {
        private String tool;
        private String containerNo;
        private String driverCode;
        private String reason;
    }

    public Optional<Plan> plan(String message, String languageName, List<AgentToolView> tools) {
        if (!runtimeConfig.llmConfigured()) {
            return Optional.empty();
        }
        Attempt first = attempt(message, languageName, tools, INITIAL_MAX_TOKENS);
        if (first.plan != null) {
            return Optional.of(first.plan);
        }
        if (!first.emptyReply) {
            log.warn("LLM fallback reason {}", first.reason);
            return Optional.empty();
        }
        int retryTokens = Math.min(INITIAL_MAX_TOKENS * 2, MAX_TOKENS_CAP);
        log.info("LLM returned an empty reply (finish={}); retrying once with max_tokens={}",
                first.finishReason, retryTokens);
        Attempt second = attempt(message, languageName, tools, retryTokens);
        if (second.plan != null) {
            return Optional.of(second.plan);
        }
        log.warn("LLM fallback reason {}", second.emptyReply ? "EMPTY_REPLY" : second.reason);
        return Optional.empty();
    }

    private Attempt attempt(String message, String languageName, List<AgentToolView> tools, int maxTokens) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", runtimeConfig.getLlmModel());
            body.put("temperature", 0.1);
            body.put("max_tokens", maxTokens);
            if (supportsReasoningEffort(runtimeConfig.getLlmModel())) {
                body.put("reasoning_effort", "low");
            }
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt(languageName, tools)));
            messages.add(Map.of("role", "user", "content", message));
            body.put("messages", messages);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(runtimeConfig.getLlmBaseUrl().replaceAll("/+$", "") + "/chat/completions"))
                    .timeout(Duration.ofSeconds(runtimeConfig.getLlmTimeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + runtimeConfig.getLlmApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = sendWithRetry(request);
            int status = response.statusCode();
            if (status == 429) {
                log.warn("LLM RATE_LIMIT (HTTP 429, proxy host={}); falling back", proxyHost());
                return Attempt.failure(false, null, "RATE_LIMIT");
            }
            if (status < 200 || status >= 300) {
                log.warn("LLM PROVIDER_ERROR (HTTP {}, proxy host={}); falling back", status, proxyHost());
                return Attempt.failure(false, null, "PROVIDER_ERROR");
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode choice = root.path("choices").path(0);
            String finishReason = choice.path("finish_reason").asText("");
            if ("length".equals(finishReason)) {
                return Attempt.failure(true, finishReason, "EMPTY_REPLY");
            }
            JsonNode content = choice.path("message").path("content");
            if (content.isMissingNode() || content.asText().isBlank()) {
                return Attempt.failure(true, finishReason, "EMPTY_REPLY");
            }
            Plan plan = objectMapper.readValue(stripFences(content.asText()), Plan.class);
            if (plan.getTool() == null || plan.getTool().isBlank()) {
                return Attempt.failure(false, finishReason, "EMPTY_REPLY");
            }
            return Attempt.success(plan);
        } catch (LlmTransportException ex) {
            log.warn("LLM {} (proxy host={}); falling back to rule-based mode", ex.reason, proxyHost());
            return Attempt.failure(false, null, ex.reason);
        } catch (Exception ex) {
            log.warn("LLM PROVIDER_ERROR ({}; proxy host={}); falling back to rule-based mode",
                    ex.toString(), proxyHost());
            return Attempt.failure(false, null, "PROVIDER_ERROR");
        }
    }

    private HttpResponse<String> sendWithRetry(HttpRequest request) throws IOException, InterruptedException {
        IOException last = null;
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                HttpResponse<String> response = client().send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();
                if ((status == 429 || status >= 500) && attempt < MAX_RETRIES) {
                    String reason = status == 429 ? "RATE_LIMIT" : "PROVIDER_ERROR";
                    log.warn("LLM {} (HTTP {}); retry {}/{} in {} ms (proxy host={})",
                            reason, status, attempt + 1, MAX_RETRIES, RETRY_BACKOFF_MS, proxyHost());
                    Thread.sleep(RETRY_BACKOFF_MS);
                    continue;
                }
                return response;
            } catch (IOException ex) {
                last = ex;
                String reason = reasonOf(ex);
                if (attempt < MAX_RETRIES) {
                    log.warn("LLM {} ({}); retry {}/{} in {} ms (proxy host={})",
                            reason, ex.getClass().getSimpleName(), attempt + 1, MAX_RETRIES,
                            RETRY_BACKOFF_MS, proxyHost());
                    Thread.sleep(RETRY_BACKOFF_MS);
                    continue;
                }
                throw new LlmTransportException(reason, ex);
            }
        }
        throw new LlmTransportException(reasonOf(last), last);
    }

    private HttpClient client() {
        HttpClient current = httpClient;
        if (current == null) {
            synchronized (this) {
                current = httpClient;
                if (current == null) {
                    current = HttpClient.newBuilder()
                            .version(HttpClient.Version.HTTP_1_1)
                            .connectTimeout(Duration.ofSeconds(5))
                            .followRedirects(HttpClient.Redirect.NORMAL)
                            .build();
                    httpClient = current;
                }
            }
        }
        return current;
    }

    private String reasonOf(Throwable ex) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof SSLHandshakeException) {
                return "TLS_HANDSHAKE";
            }
            if (cause instanceof HttpTimeoutException || cause instanceof SocketTimeoutException) {
                return "TIMEOUT";
            }
            String message = cause.getMessage() == null ? "" : cause.getMessage().toLowerCase();
            if (message.contains("timed out")) {
                return "TIMEOUT";
            }
            if (message.contains("reset") || message.contains("handshake")) {
                return "TLS_HANDSHAKE";
            }
            cause = cause.getCause();
        }
        return "PROVIDER_ERROR";
    }

    private String proxyHost() {
        return System.getProperty("https.proxyHost", System.getProperty("http.proxyHost", "direct"));
    }

    private boolean supportsReasoningEffort(String model) {
        return model != null && model.startsWith("openai/gpt-oss");
    }

    private static final class LlmTransportException extends IOException {
        private final String reason;

        private LlmTransportException(String reason, Throwable cause) {
            super(reason, cause);
            this.reason = reason;
        }
    }

    private static final class Attempt {
        private final Plan plan;
        private final boolean emptyReply;
        private final String finishReason;
        private final String reason;

        private Attempt(Plan plan, boolean emptyReply, String finishReason, String reason) {
            this.plan = plan;
            this.emptyReply = emptyReply;
            this.finishReason = finishReason;
            this.reason = reason;
        }

        private static Attempt success(Plan plan) {
            return new Attempt(plan, false, null, null);
        }

        private static Attempt failure(boolean emptyReply, String finishReason, String reason) {
            return new Attempt(null, emptyReply, finishReason, reason);
        }
    }

    private String systemPrompt(String languageName, List<AgentToolView> tools) {
        StringBuilder builder = new StringBuilder();
        builder.append("You are the YARDOS container-yard dispatcher assistant. ")
                .append("Answer the user in ").append(languageName).append(". ")
                .append("Choose exactly one tool from the catalog and reply with JSON only, no prose and no code fences. ")
                .append("Schema: {\"tool\":\"<name>\",\"containerNo\":\"<optional>\",\"driverCode\":\"<optional>\",\"reason\":\"<short>\"}. ")
                .append("Never claim an order was created; the backend only proposes and a human confirms. ")
                .append("When the user asks to dispatch or send a container you MUST finish with propose_dispatch. ")
                .append("Tools: ");
        tools.forEach(tool -> builder.append(tool.getName()).append(" (").append(tool.getArgs()).append("); "));
        return builder.toString();
    }

    private String stripFences(String value) {
        String text = value.trim();
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            text = firstNewline >= 0 ? text.substring(firstNewline + 1) : text;
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
        }
        return text.trim();
    }
}
