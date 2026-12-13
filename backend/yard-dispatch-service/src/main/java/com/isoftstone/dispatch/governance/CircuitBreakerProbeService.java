package com.isoftstone.dispatch.governance;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The annotated method must live in its own bean so the Spring proxy can see
 * the {@link SentinelResource} annotation. A self-invocation inside the
 * controller would bypass the Sentinel aspect.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CircuitBreakerProbeService {

    private final CircuitBreakerDemo demo;

    @SentinelResource(value = CircuitBreakerDemo.RESOURCE, blockHandler = "blocked")
    public Map<String, Object> probe() {
        long started = System.currentTimeMillis();
        demo.applyMode();
        long rtMs = System.currentTimeMillis() - started;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ok", true);
        data.put("blocked", false);
        data.put("rtMs", rtMs);
        data.put("mode", demo.getMode());
        data.put("state", demo.getState().name());
        return data;
    }

    /**
     * Same return type as {@link #probe()} and a trailing {@link BlockException}
     * parameter, which is what Sentinel requires for a block handler.
     */
    public Map<String, Object> blocked(BlockException exception) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ok", false);
        data.put("blocked", true);
        data.put("blockType", exception.getClass().getSimpleName());
        data.put("mode", demo.getMode());
        data.put("state", demo.getState().name());
        data.put("message", "Circuit breaker is OPEN; the probe was rejected before the call");
        return data;
    }
}
