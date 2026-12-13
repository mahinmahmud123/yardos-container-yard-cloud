package com.isoftstone.agent.web;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.isoftstone.agent.config.AgentRuntimeConfig;
import com.isoftstone.agent.config.InstanceInfo;
import com.isoftstone.agent.governance.SentinelRules;
import com.isoftstone.agent.service.AgentService;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.agent.AgentChatRequest;
import com.isoftstone.common.dto.agent.AgentChatResponse;
import com.isoftstone.common.dto.agent.AgentConfirmRequest;
import com.isoftstone.common.dto.agent.AgentConfirmResponse;
import com.isoftstone.common.dto.agent.AgentProposalView;
import com.isoftstone.common.dto.agent.AgentToolView;
import com.isoftstone.common.exception.BizException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;
    private final InstanceInfo instanceInfo;
    private final AgentRuntimeConfig runtimeConfig;

    @PostMapping("/chat")
    @SentinelResource(value = SentinelRules.AGENT_CHAT,
            blockHandler = "chatBlocked",
            fallback = "chatFallback",
            exceptionsToIgnore = BizException.class)
    public ResponseEntity<Result<AgentChatResponse>> chat(@Valid @RequestBody AgentChatRequest request,
                                                          @RequestHeader(value = "Accept-Language", required = false) String language) {
        return ResponseEntity.ok(Result.success(agentService.chat(request.getMessage(), language)));
    }

    public ResponseEntity<Result<AgentChatResponse>> chatBlocked(AgentChatRequest request, String language,
                                                                 BlockException ex) {
        log.warn("Sentinel blocked agent chat");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Result.error(429,
                "Agent chat is rate-limited by Sentinel. Please retry in a moment.", null));
    }

    public ResponseEntity<Result<AgentChatResponse>> chatFallback(AgentChatRequest request, String language,
                                                                  Throwable ex) {
        log.warn("Sentinel fallback for agent chat: {}", ex.toString());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Result.error(503,
                "The agent is temporarily degraded: " + ex.getMessage(), null));
    }

    @PostMapping("/confirm")
    public Result<AgentConfirmResponse> confirm(@Valid @RequestBody AgentConfirmRequest request) {
        return Result.success(agentService.confirm(request.getProposalNo(), request.getDecision()));
    }

    @GetMapping("/tools")
    public Result<List<AgentToolView>> tools() {
        return Result.success(agentService.tools());
    }

    @GetMapping("/proposals")
    public Result<List<AgentProposalView>> proposals(@RequestParam(defaultValue = "10") int limit) {
        return Result.success(agentService.proposals(limit));
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.success(agentService.stats());
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-ai-agent-service");
        data.put("instanceId", instanceInfo.instanceId());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-ai-agent-service");
        data.put("status", "UP");
        data.put("mode", runtimeConfig.llmConfigured() ? "llm" : "rule-based");
        data.put("model", runtimeConfig.getLlmModel());
        data.put("apiKeyConfigured", runtimeConfig.llmConfigured());
        data.put("keyPresent", runtimeConfig.llmConfigured());
        data.put("maxSteps", runtimeConfig.getMaxSteps());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @PostMapping("/admin/reset")
    public Result<Map<String, Object>> reset() {
        int deleted = agentService.resetDemoState();
        return Result.success(Map.of("deletedProposals", deleted, "instancePort", instanceInfo.getPort()));
    }
}
