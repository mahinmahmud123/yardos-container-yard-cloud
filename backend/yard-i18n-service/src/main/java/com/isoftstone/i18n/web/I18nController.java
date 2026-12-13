package com.isoftstone.i18n.web;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.i18n.I18nMessageView;
import com.isoftstone.common.dto.i18n.TranslateRequest;
import com.isoftstone.common.dto.i18n.TranslateResponse;
import com.isoftstone.i18n.config.InstanceInfo;
import com.isoftstone.i18n.governance.SentinelRules;
import com.isoftstone.i18n.service.I18nService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/i18n")
@RequiredArgsConstructor
public class I18nController {

    private final I18nService i18nService;
    private final InstanceInfo instanceInfo;

    @GetMapping("/messages")
    public Result<List<I18nMessageView>> messages(@RequestParam(defaultValue = "en") String lang,
                                                  @RequestParam(required = false) String codes) {
        return Result.success(i18nService.messages(lang, codes));
    }

    @GetMapping("/languages")
    public Result<List<String>> languages() {
        return Result.success(I18nService.LANGUAGES);
    }

    @PostMapping("/translate")
    @SentinelResource(value = SentinelRules.I18N_TRANSLATE,
            blockHandler = "translateBlocked",
            exceptionsToIgnore = com.isoftstone.common.exception.BizException.class)
    public Result<TranslateResponse> translate(@Valid @RequestBody TranslateRequest request) {
        return Result.success(i18nService.translate(request));
    }

    public ResponseEntity<Result<TranslateResponse>> translateBlocked(TranslateRequest request,
                                                                       BlockException ex) {
        log.warn("Sentinel blocked i18n translate");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Result.error(429,
                "Translation is rate-limited by Sentinel. Please retry in a moment.", null));
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.success(i18nService.stats());
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-i18n-service");
        data.put("instanceId", instanceInfo.instanceId());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @PostMapping("/admin/reset")
    public Result<Map<String, Object>> reset() {
        int cleared = i18nService.resetCache();
        return Result.success(Map.of("clearedEntries", cleared, "instancePort", instanceInfo.getPort()));
    }
}
