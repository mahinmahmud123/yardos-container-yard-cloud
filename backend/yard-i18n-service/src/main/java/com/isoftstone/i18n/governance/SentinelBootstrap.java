package com.isoftstone.i18n.governance;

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

    @Value("${yard.i18n.sentinel-qps:10}")
    private double initialQps;

    @PostConstruct
    public void installInitialRule() {
        FlowRule rule = new FlowRule(SentinelRules.I18N_TRANSLATE);
        rule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        rule.setCount(initialQps);
        rule.setLimitApp("default");
        rule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        FlowRuleManager.loadRules(List.of(rule));
        log.info("Sentinel initial rule installed: resource={}, QPS={}", SentinelRules.I18N_TRANSLATE, initialQps);
    }
}
