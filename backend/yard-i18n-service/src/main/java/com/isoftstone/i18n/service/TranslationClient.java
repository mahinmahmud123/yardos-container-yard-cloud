package com.isoftstone.i18n.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isoftstone.i18n.config.I18nRuntimeConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Minimal OpenAI-compatible translation client. It uses plain HTTP so the demo
 * needs no extra framework. The API key comes from the environment only.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TranslationClient {

    private static final Map<String, String> LANGUAGE_NAMES = Map.of(
            "en", "English",
            "zh-CN", "Simplified Chinese",
            "bn", "Bengali",
            "nl", "Dutch",
            "de", "German",
            "fr", "French",
            "es", "Spanish",
            "pt", "Portuguese"
    );

    private final I18nRuntimeConfig runtimeConfig;
    private final ObjectMapper objectMapper;

    public Optional<String> translate(String text, String targetLang) {
        if (!runtimeConfig.llmConfigured()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", runtimeConfig.getLlmModel());
            body.put("temperature", 0);
            body.put("max_tokens", 400);
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content",
                    "You are a professional translator for a container-yard logistics system. "
                            + "Return only the translated sentence, without quotes, notes or code fences."));
            messages.add(Map.of("role", "user", "content",
                    "Translate into " + languageName(targetLang) + ":\n\n" + text));
            body.put("messages", messages);

            int timeout = runtimeConfig.getLlmTimeoutSeconds() > 0 ? runtimeConfig.getLlmTimeoutSeconds() : 10;
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(3))
                    .build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(runtimeConfig.getLlmBaseUrl().replaceAll("/+$", "") + "/chat/completions"))
                    .timeout(Duration.ofSeconds(timeout))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + runtimeConfig.getLlmApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Translation endpoint returned HTTP {}; returning the original text", response.statusCode());
                return Optional.empty();
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.asText().isBlank()) {
                return Optional.empty();
            }
            String translated = stripFences(content.asText());
            return translated.isBlank() ? Optional.empty() : Optional.of(translated);
        } catch (Exception ex) {
            log.warn("Translation call failed ({}); returning the original text", ex.toString());
            return Optional.empty();
        }
    }

    private String languageName(String lang) {
        return LANGUAGE_NAMES.getOrDefault(lang, lang);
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
