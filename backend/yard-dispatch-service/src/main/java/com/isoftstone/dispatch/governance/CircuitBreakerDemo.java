package com.isoftstone.dispatch.governance;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.degrade.circuitbreaker.CircuitBreaker;
import com.alibaba.csp.sentinel.slots.block.degrade.circuitbreaker.EventObserverRegistry;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A small, isolated Sentinel circuit breaker used by the Governance Lab.
 *
 * <p>The probe resource is deliberately separate from
 * {@code createDispatchOrder}, so the rate-limit (HTTP 429) and chaos
 * fallback (HTTP 503) demonstrations keep their original behaviour.</p>
 *
 * <p>The rule uses the average-response-time strategy: five or more calls in a
 * ten-second window, where at least half are slower than 150 ms, open the
 * breaker for eight seconds. Sentinel then moves it to HALF_OPEN and allows a
 * probe call. A fast probe closes it again; a slow probe re-opens it.</p>
 */
@Slf4j
@Component
public class CircuitBreakerDemo {

    public static final String RESOURCE = "circuitBreakerProbe";
    public static final String MODE_NORMAL = "normal";
    public static final String MODE_SLOW = "slow";
    public static final String MODE_FAIL = "fail";

    private static final double MAX_RT_MS = 150.0;
    private static final double SLOW_RATIO = 0.5;
    private static final int MIN_REQUESTS = 5;
    private static final int TIME_WINDOW_SECONDS = 8;
    private static final int STAT_INTERVAL_MS = 10000;
    private static final int MAX_HISTORY = 12;

    private final AtomicReference<CircuitBreaker.State> state =
            new AtomicReference<>(CircuitBreaker.State.CLOSED);
    private final Deque<Map<String, Object>> transitions = new ConcurrentLinkedDeque<>();
    private volatile String mode = MODE_NORMAL;

    @PostConstruct
    public void init() {
        EventObserverRegistry.getInstance().addStateChangeObserver("yard-cb-demo",
                (previous, next, rule, snapshotValue) -> {
                    if (rule == null || !RESOURCE.equals(rule.getResource())) {
                        return;
                    }
                    state.set(next);
                    Map<String, Object> event = new LinkedHashMap<>();
                    event.put("from", previous.name());
                    event.put("to", next.name());
                    event.put("at", Instant.now().toString());
                    if (snapshotValue != null) {
                        event.put("value", Math.round(snapshotValue * 100.0) / 100.0);
                    }
                    transitions.addFirst(event);
                    while (transitions.size() > MAX_HISTORY) {
                        transitions.removeLast();
                    }
                    log.info("Circuit breaker {} -> {} (value={})", previous, next, snapshotValue);
                });
        installRule();
    }

    public void installRule() {
        DegradeRule rule = new DegradeRule(RESOURCE)
                .setGrade(RuleConstant.DEGRADE_GRADE_RT)
                .setCount(MAX_RT_MS)
                .setTimeWindow(TIME_WINDOW_SECONDS)
                .setMinRequestAmount(MIN_REQUESTS)
                .setStatIntervalMs(STAT_INTERVAL_MS)
                .setSlowRatioThreshold(SLOW_RATIO);
        DegradeRuleManager.loadRules(List.of(rule));
        log.info("Sentinel degrade rule installed: resource={}, maxRt={}ms, slowRatio={}, minRequests={}, window={}s",
                RESOURCE, MAX_RT_MS, SLOW_RATIO, MIN_REQUESTS, TIME_WINDOW_SECONDS);
    }

    public Map<String, Object> snapshot() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("resource", RESOURCE);
        data.put("state", state.get().name());
        data.put("mode", mode);
        data.put("transitions", List.copyOf(transitions));

        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("grade", "AVG_RT");
        rule.put("maxRtMs", MAX_RT_MS);
        rule.put("slowRatioThreshold", SLOW_RATIO);
        rule.put("minRequestAmount", MIN_REQUESTS);
        rule.put("statIntervalMs", STAT_INTERVAL_MS);
        rule.put("timeWindowSeconds", TIME_WINDOW_SECONDS);
        data.put("rule", rule);

        Map<String, Object> modes = new LinkedHashMap<>();
        modes.put(MODE_NORMAL, "Fast call, about 5 ms");
        modes.put(MODE_SLOW, "Slow call, about 300 ms");
        modes.put(MODE_FAIL, "Throws immediately");
        data.put("modes", modes);
        return data;
    }

    public void setMode(String requested) {
        String next = requested == null ? MODE_NORMAL : requested.trim().toLowerCase();
        if (!List.of(MODE_NORMAL, MODE_SLOW, MODE_FAIL).contains(next)) {
            throw new IllegalArgumentException("Unsupported circuit breaker mode: " + requested);
        }
        mode = next;
        log.info("Circuit breaker probe mode set to {}", next);
    }

    public String getMode() {
        return mode;
    }

    public CircuitBreaker.State getState() {
        return state.get();
    }

    /**
     * Applies the current probe mode. Kept in this bean so the controller can
     * report the mode while the annotated probe service stays small.
     */
    public void applyMode() {
        switch (mode) {
            case MODE_SLOW -> {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
            case MODE_FAIL -> throw new IllegalStateException(
                    "Simulated downstream failure for the circuit breaker demo");
            default -> {
                // Fast call, no delay.
            }
        }
    }

    /**
     * Clears the transition log and reinstalls the rule. Reloading the rule
     * gives the demo a fresh breaker so the next experiment starts CLOSED.
     */
    public void reset() {
        transitions.clear();
        state.set(CircuitBreaker.State.CLOSED);
        DegradeRuleManager.loadRules(List.of());
        installRule();
        mode = MODE_NORMAL;
        log.info("Circuit breaker demo reset to CLOSED");
    }
}
