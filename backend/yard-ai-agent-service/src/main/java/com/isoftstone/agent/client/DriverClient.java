package com.isoftstone.agent.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.driver.DriverView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@FeignClient(name = "yard-driver-service", configuration = FeignSupportConfig.class)
public interface DriverClient {

    @GetMapping("/api/drivers/available")
    Result<List<DriverView>> available();
}
