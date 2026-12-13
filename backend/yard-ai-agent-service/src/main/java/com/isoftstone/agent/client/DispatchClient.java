package com.isoftstone.agent.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.dispatch.DispatchRequest;
import com.isoftstone.common.dto.dispatch.DispatchResult;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "yard-dispatch-service", configuration = FeignSupportConfig.class)
public interface DispatchClient {

    @PostMapping("/api/dispatch/orders")
    Result<DispatchResult> create(@RequestBody DispatchRequest request);
}
