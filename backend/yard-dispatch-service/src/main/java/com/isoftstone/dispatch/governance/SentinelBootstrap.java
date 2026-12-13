package com.isoftstone.dispatch.governance;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class SentinelBootstrap {

    @Value("${yard.dispatch.sentinel-qps:50}")
    private double initialQps;

    @PostConstruct
    public void installInitialRule() {
        applyQps(initialQps);
        log.info("Sentinel initial rule installed: resource={}, QPS={}",
                SentinelRules.CREATE_DISPATCH, initialQps);
    }

    public static void applyQps(double qps) {
        FlowRule rule = new FlowRule(SentinelRules.CREATE_DISPATCH);
        rule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        rule.setCount(qps);
        rule.setLimitApp("default");
        rule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        FlowRuleManager.loadRules(List.of(rule));
    }

    public static void disable() {
        FlowRuleManager.loadRules(List.of());
    }
}
