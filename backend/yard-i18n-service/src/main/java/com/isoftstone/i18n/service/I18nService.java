package com.isoftstone.i18n.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.isoftstone.common.dto.i18n.I18nMessageView;
import com.isoftstone.common.dto.i18n.TranslateRequest;
import com.isoftstone.common.dto.i18n.TranslateResponse;
import com.isoftstone.common.exception.BizException;
import com.isoftstone.i18n.client.AuditRecorder;
import com.isoftstone.i18n.config.I18nRuntimeConfig;
import com.isoftstone.i18n.config.InstanceInfo;
import com.isoftstone.i18n.domain.I18nMessage;
import com.isoftstone.i18n.mapper.I18nMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class I18nService {

    public static final List<String> LANGUAGES = List.of("en", "zh-CN", "bn", "nl", "de", "fr", "es", "pt");
    private static final String FALLBACK_LANG = "en";

    private final I18nMessageMapper messageMapper;
    private final I18nRuntimeConfig runtimeConfig;
    private final TranslationClient translationClient;
    private final InstanceInfo instanceInfo;
    private final AuditRecorder auditRecorder;

    /**
     * Templates are tiny and read-mostly, so a bounded in-process cache keeps
     * the notification fan-out off MySQL.
     */
    private final Cache<String, Optional<I18nMessageView>> messageCache = Caffeine.newBuilder()
            .maximumSize(4000)
            .expireAfterWrite(Duration.ofMinutes(10))
            .build();

    /**
     * Free-text translations are cached by (text hash, target language) so the
     * same sentence is never sent to the model twice.
     */
    private final Cache<String, TranslateResponse> translationCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofHours(1))
            .build();

    public List<I18nMessageView> messages(String lang, String codes) {
        String language = normalizeLang(lang);
        List<String> codeList = parseCodes(codes);
        if (codeList == null) {
            return messageMapper.selectList(new LambdaQueryWrapper<I18nMessage>()
                            .eq(I18nMessage::getLang, language)
                            .orderByAsc(I18nMessage::getMessageCode))
                    .stream()
                    .map(row -> toView(row, false))
                    .toList();
        }
        List<I18nMessageView> out = new ArrayList<>(codeList.size());
        for (String code : codeList) {
            I18nMessageView view = messageCache.get(cacheKey(language, code),
                    key -> Optional.ofNullable(load(language, code))).orElse(null);
            if (view == null) {
                throw BizException.notFound("No i18n message for code " + code + " in " + language);
            }
            out.add(view);
        }
        return out;
    }

    public TranslateResponse translate(TranslateRequest request) {
        long started = System.currentTimeMillis();
        String targetLang = normalizeLang(request.getTargetLang());
        String sourceLang = request.getSourceLang() == null || request.getSourceLang().isBlank()
                ? "auto" : normalizeLang(request.getSourceLang());
        String text = request.getText().trim();
        String key = hash(text) + "|" + targetLang;

        TranslateResponse cached = translationCache.getIfPresent(key);
        if (cached != null) {
            TranslateResponse hit = copy(cached);
            hit.setCached(true);
            hit.setElapsedMs(System.currentTimeMillis() - started);
            hit.setInstancePort(instanceInfo.getPort());
            log.info("Translation cache hit for {} -> {}, port={}", sourceLang, targetLang, instanceInfo.getPort());
            return hit;
        }

        Optional<String> translated = translationClient.translate(text, targetLang);
        boolean ok = translated.isPresent();
        TranslateResponse response = TranslateResponse.builder()
                .original(text)
                .translation(ok ? translated.get() : text)
                .targetLang(targetLang)
                .sourceLang(sourceLang)
                .translated(ok)
                .cached(false)
                .mode(ok ? "llm" : "original")
                .elapsedMs(System.currentTimeMillis() - started)
                .instancePort(instanceInfo.getPort())
                .build();
        translationCache.put(key, response);
        auditRecorder.record("I18N_TRANSLATED", "LANGUAGE", targetLang, "SUCCESS",
                "mode=" + response.getMode() + "; chars=" + text.length() + "; cached=false");
        log.info("Translation {} -> {} mode={} chars={} elapsed={}ms, port={}", sourceLang, targetLang,
                response.getMode(), text.length(), response.getElapsedMs(), instanceInfo.getPort());
        return response;
    }

    public Map<String, Object> stats() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("languages", LANGUAGES);
        data.put("messages", messageMapper.selectCount(null));
        data.put("messageCacheSize", messageCache.estimatedSize());
        data.put("translationCacheSize", translationCache.estimatedSize());
        data.put("llmConfigured", runtimeConfig.llmConfigured());
        data.put("llmModel", runtimeConfig.getLlmModel());
        data.put("sentinelQps", runtimeConfig.getSentinelQps());
        data.put("instancePort", instanceInfo.getPort());
        data.put("generatedAt", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        return data;
    }

    public int resetCache() {
        long messages = messageCache.estimatedSize();
        long translations = translationCache.estimatedSize();
        messageCache.invalidateAll();
        translationCache.invalidateAll();
        log.info("i18n caches cleared: messages={}, translations={}, port={}", messages, translations,
                instanceInfo.getPort());
        return (int) (messages + translations);
    }

    private I18nMessageView load(String language, String code) {
        I18nMessage row = selectOne(language, code);
        if (row != null) {
            return toView(row, false);
        }
        if (!FALLBACK_LANG.equals(language)) {
            I18nMessage fallback = selectOne(FALLBACK_LANG, code);
            if (fallback != null) {
                return toView(fallback, true);
            }
        }
        return null;
    }

    private I18nMessage selectOne(String language, String code) {
        return messageMapper.selectOne(new LambdaQueryWrapper<I18nMessage>()
                .eq(I18nMessage::getLang, language)
                .eq(I18nMessage::getMessageCode, code)
                .last("LIMIT 1"));
    }

    private I18nMessageView toView(I18nMessage row, boolean fallback) {
        return I18nMessageView.builder()
                .code(row.getMessageCode())
                .lang(row.getLang())
                .template(row.getTemplate())
                .fallback(fallback)
                .build();
    }

    private TranslateResponse copy(TranslateResponse source) {
        return TranslateResponse.builder()
                .original(source.getOriginal())
                .translation(source.getTranslation())
                .targetLang(source.getTargetLang())
                .sourceLang(source.getSourceLang())
                .translated(source.isTranslated())
                .cached(source.isCached())
                .mode(source.getMode())
                .elapsedMs(source.getElapsedMs())
                .instancePort(source.getInstancePort())
                .build();
    }

    private List<String> parseCodes(String codes) {
        if (codes == null || codes.isBlank()) {
            return null;
        }
        return Arrays.stream(codes.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> value.toUpperCase(Locale.ROOT))
                .distinct()
                .toList();
    }

    private String cacheKey(String language, String code) {
        return language + "|" + code;
    }

    private String hash(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return Integer.toHexString(text.hashCode());
        }
    }

    /**
     * Accepts the header/browser spellings (zh, zh-cn, pt-BR) and maps them to
     * the eight locale ids used by the front end.
     */
    public String normalizeLang(String lang) {
        if (lang == null || lang.isBlank()) {
            return FALLBACK_LANG;
        }
        String value = lang.trim().replace('_', '-').toLowerCase(Locale.ROOT);
        if (value.startsWith("zh")) {
            return "zh-CN";
        }
        for (String supported : LANGUAGES) {
            if (supported.toLowerCase(Locale.ROOT).equals(value)) {
                return supported;
            }
        }
        int dash = value.indexOf('-');
        String base = dash > 0 ? value.substring(0, dash) : value;
        for (String supported : LANGUAGES) {
            if (supported.equalsIgnoreCase(base)) {
                return supported;
            }
        }
        return FALLBACK_LANG;
    }
}
