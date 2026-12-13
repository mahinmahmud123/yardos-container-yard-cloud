package com.isoftstone.billing.web;

import com.isoftstone.billing.config.InstanceInfo;
import com.isoftstone.billing.service.BillingService;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.billing.BillingChargeRequest;
import com.isoftstone.common.dto.billing.BillingChargeView;
import com.isoftstone.common.dto.billing.BillingStats;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/billing")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;
    private final InstanceInfo instanceInfo;

    @GetMapping
    public Result<List<BillingChargeView>> list(@RequestParam(required = false) String status,
                                                @RequestParam(required = false) String keyword) {
        return Result.success(billingService.list(status, keyword));
    }

    @GetMapping("/stats")
    public Result<BillingStats> stats() {
        return Result.success(billingService.stats());
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-billing-service");
        data.put("instanceId", instanceInfo.instanceId());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @GetMapping("/estimate")
    public Result<Map<String, Object>> estimate(@RequestParam(required = false) BigDecimal distanceKm,
                                                @RequestParam(required = false) Integer weightKg) {
        return Result.success(billingService.estimate(distanceKm, weightKg));
    }

    @GetMapping("/{chargeNo}")
    public Result<BillingChargeView> get(@PathVariable String chargeNo) {
        return Result.success(billingService.get(chargeNo));
    }

    @PostMapping("/charges")
    public Result<BillingChargeView> create(@Valid @RequestBody BillingChargeRequest request) {
        return Result.success(billingService.create(request));
    }

    @PostMapping("/{chargeNo}/pay")
    public Result<BillingChargeView> pay(@PathVariable String chargeNo) {
        return Result.success(billingService.pay(chargeNo));
    }

    @PostMapping("/void/{orderNo}")
    public Result<BillingChargeView> voidByOrder(@PathVariable String orderNo) {
        return Result.success(billingService.voidByOrder(orderNo));
    }

    @PostMapping("/admin/reset")
    public Result<Map<String, Object>> reset() {
        int deleted = billingService.resetDemoState();
        return Result.success(Map.of("deletedCharges", deleted, "instancePort", instanceInfo.getPort()));
    }
}
