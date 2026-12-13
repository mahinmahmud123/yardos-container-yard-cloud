package com.isoftstone.dispatch.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.driver.DriverCheckResponse;
import com.isoftstone.common.dto.driver.DriverStats;
import com.isoftstone.common.dto.driver.DriverView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Map;

@FeignClient(name = "yard-driver-service", configuration = FeignSupportConfig.class)
public interface DriverClient {

    @GetMapping("/api/drivers/{driverCode}")
    Result<DriverView> get(@PathVariable("driverCode") String driverCode);

    @PostMapping("/api/drivers/{driverCode}/check")
    Result<DriverCheckResponse> check(@PathVariable("driverCode") String driverCode);

    @PostMapping("/api/drivers/{driverCode}/assign")
    Result<DriverView> assign(@PathVariable("driverCode") String driverCode);

    @PostMapping("/api/drivers/{driverCode}/release")
    Result<DriverView> release(@PathVariable("driverCode") String driverCode);

    @GetMapping("/api/drivers/stats")
    Result<DriverStats> stats();

    @PostMapping("/api/drivers/admin/reset")
    Result<Map<String, Object>> reset();
}
