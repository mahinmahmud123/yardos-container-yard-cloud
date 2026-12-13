package com.isoftstone.agent.client;

import com.isoftstone.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@FeignClient(name = "yard-billing-service", configuration = FeignSupportConfig.class)
public interface BillingClient {

    @GetMapping("/api/billing/estimate")
    Result<Map<String, Object>> estimate(@RequestParam("distanceKm") BigDecimal distanceKm,
                                         @RequestParam("weightKg") Integer weightKg);

    @GetMapping("/api/billing/charges")
    Result<List<Map<String, Object>>> charges(@RequestParam(value = "status", required = false) String status);

    @GetMapping("/api/billing/stats")
    Result<Map<String, Object>> stats();
}
