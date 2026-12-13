package com.isoftstone.dispatch.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.billing.BillingChargeRequest;
import com.isoftstone.common.dto.billing.BillingChargeView;
import com.isoftstone.common.dto.billing.BillingStats;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "yard-billing-service", configuration = FeignSupportConfig.class)
public interface BillingClient {

    @PostMapping("/api/billing/charges")
    Result<BillingChargeView> charge(@RequestBody BillingChargeRequest request);

    @PostMapping("/api/billing/void/{orderNo}")
    Result<BillingChargeView> voidByOrder(@PathVariable("orderNo") String orderNo);

    @GetMapping("/api/billing/{chargeNo}")
    Result<BillingChargeView> get(@PathVariable("chargeNo") String chargeNo);

    @GetMapping("/api/billing/stats")
    Result<BillingStats> stats();

    @PostMapping("/api/billing/admin/reset")
    Result<Map<String, Object>> reset();
}
