package com.isoftstone.agent.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.dispatch.DashboardSummary;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "yard-dispatch-service", contextId = "agentDashboardClient", configuration = FeignSupportConfig.class)
public interface DashboardClient {

    @GetMapping("/api/dashboard/summary")
    Result<DashboardSummary> summary();
}
