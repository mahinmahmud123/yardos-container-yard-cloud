package com.isoftstone.dispatch.web;

import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import com.alibaba.csp.sentinel.node.ClusterNode;
import com.alibaba.csp.sentinel.slots.clusterbuilder.ClusterBuilderSlot;
import com.isoftstone.common.api.Result;
import com.isoftstone.dispatch.config.DispatchRuntimeConfig;
import com.isoftstone.dispatch.config.InstanceInfo;
import com.isoftstone.dispatch.governance.ChaosState;
import com.isoftstone.dispatch.governance.CircuitBreakerDemo;
import com.isoftstone.dispatch.governance.CircuitBreakerProbeService;
import com.isoftstone.dispatch.governance.SentinelBootstrap;
import com.isoftstone.dispatch.governance.SentinelRules;
import com.isoftstone.dispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/governance")
@RequiredArgsConstructor
public class GovernanceController {

    private final ChaosState chaosState;
    private final DispatchRuntimeConfig runtimeConfig;
    private final InstanceInfo instanceInfo;
    private final DispatchService dispatchService;
    private final CircuitBreakerDemo circuitBreakerDemo;
    private final CircuitBreakerProbeService circuitBreakerProbeService;

    @GetMapping("/sentinel")
    public Result<Map<String, Object>> sentinel() {
        return Result.success(sentinelSnapshot());
    }

    @PostMapping("/sentinel")
    public Result<Map<String, Object>> applyQps(@RequestParam(defaultValue = "1") double qps) {
        if (qps <= 0) {
            SentinelBootstrap.disable();
        } else if (qps > 1000) {
            return Result.error(400, "qps must be between 0 and 1000");
        } else {
            SentinelBootstrap.applyQps(qps);
        }
        return Result.success(sentinelSnapshot());
    }

    @DeleteMapping("/sentinel")
    public Result<Map<String, Object>> disableSentinel() {
        SentinelBootstrap.disable();
        return Result.success(sentinelSnapshot());
    }

    @GetMapping("/chaos")
    public Result<Map<String, Object>> chaos() {
        return Result.success(chaosSnapshot());
    }

    @PostMapping("/chaos")
    public Result<Map<String, Object>> toggleChaos(@RequestParam boolean enabled,
                                                   @RequestParam(required = false) String phase) {
        chaosState.setEnabled(enabled);
        if (phase != null && !phase.isBlank()) {
            chaosState.setPhase(phase.trim().toLowerCase());
        }
        return Result.success(chaosSnapshot());
    }

    @GetMapping("/circuit-breaker")
    public Result<Map<String, Object>> circuitBreaker() {
        return Result.success(circuitBreakerDemo.snapshot());
    }

    @PostMapping("/circuit-breaker")
    public Result<Map<String, Object>> configureCircuitBreaker(
            @RequestParam(defaultValue = CircuitBreakerDemo.MODE_NORMAL) String mode) {
        try {
            circuitBreakerDemo.setMode(mode);
        } catch (IllegalArgumentException ex) {
            return Result.error(400, ex.getMessage());
        }
        return Result.success(circuitBreakerDemo.snapshot());
    }

    @PostMapping("/circuit-breaker/reset")
    public Result<Map<String, Object>> resetCircuitBreaker() {
        circuitBreakerDemo.reset();
        return Result.success(circuitBreakerDemo.snapshot());
    }

    @PostMapping("/circuit-breaker/probe")
    public Result<Map<String, Object>> probeCircuitBreaker() {
        Map<String, Object> probe;
        try {
            probe = circuitBreakerProbeService.probe();
        } catch (Exception ex) {
            probe = new LinkedHashMap<>();
            probe.put("ok", false);
            probe.put("blocked", false);
            probe.put("error", ex.getMessage());
            probe.put("mode", circuitBreakerDemo.getMode());
            probe.put("state", circuitBreakerDemo.getState().name());
        }
        Map<String, Object> data = new LinkedHashMap<>(circuitBreakerDemo.snapshot());
        data.put("probe", probe);
        return Result.success(data);
    }

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sentinel", sentinelSnapshot());
        data.put("chaos", chaosSnapshot());
        data.put("circuitBreaker", circuitBreakerDemo.snapshot());
        data.put("config", Map.of(
                "baseFee", runtimeConfig.getBaseFee(),
                "perKm", runtimeConfig.getPerKm(),
                "prioritySurcharge", runtimeConfig.getPrioritySurcharge(),
                "defaultDistanceKm", runtimeConfig.getDefaultDistanceKm(),
                "currency", runtimeConfig.getCurrency()));
        data.put("dispatchPort", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @PostMapping("/reset-demo")
    public Result<Map<String, Object>> resetDemo() {
        return Result.success(dispatchService.resetDemo());
    }

    private Map<String, Object> sentinelSnapshot() {
        List<FlowRule> rules = FlowRuleManager.getRules();
        FlowRule rule = rules.stream()
                .filter(r -> SentinelRules.CREATE_DISPATCH.equals(r.getResource()))
                .findFirst().orElse(null);
        ClusterNode node = ClusterBuilderSlot.getClusterNode(SentinelRules.CREATE_DISPATCH);
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("passQps", node == null ? 0.0 : node.passQps());
        metrics.put("blockQps", node == null ? 0.0 : node.blockQps());
        metrics.put("totalRequest", node == null ? 0L : node.totalRequest());
        metrics.put("blockRequest", node == null ? 0L : node.blockRequest());
        metrics.put("totalSuccess", node == null ? 0L : node.totalSuccess());
        metrics.put("totalException", node == null ? 0L : node.totalException());
        metrics.put("averageRtMs", node == null ? 0.0 : node.avgRt());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("resource", SentinelRules.CREATE_DISPATCH);
        data.put("enabled", rule != null);
        data.put("qps", rule == null ? null : rule.getCount());
        data.put("ruleCount", rules.size());
        data.put("metrics", metrics);
        data.put("instancePort", instanceInfo.getPort());
        return data;
    }

    private Map<String, Object> chaosSnapshot() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("enabled", chaosState.isEnabled());
        data.put("phase", chaosState.getPhase());
        data.put("reason", chaosState.getReason());
        data.put("instancePort", instanceInfo.getPort());
        return data;
    }
}
