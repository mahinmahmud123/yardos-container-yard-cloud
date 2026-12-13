package com.isoftstone.dispatch.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.container.ContainerCheckRequest;
import com.isoftstone.common.dto.container.ContainerCheckResponse;
import com.isoftstone.common.dto.container.ContainerStats;
import com.isoftstone.common.dto.container.ContainerView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "yard-container-service", configuration = FeignSupportConfig.class)
public interface ContainerClient {

    @GetMapping("/api/containers/{containerNo}")
    Result<ContainerView> get(@PathVariable("containerNo") String containerNo);

    @PostMapping("/api/containers/{containerNo}/check")
    Result<ContainerCheckResponse> check(@PathVariable("containerNo") String containerNo,
                                         @RequestBody ContainerCheckRequest request);

    @PostMapping("/api/containers/{containerNo}/dispatch")
    Result<ContainerView> dispatch(@PathVariable("containerNo") String containerNo);

    @PostMapping("/api/containers/{containerNo}/release")
    Result<ContainerView> release(@PathVariable("containerNo") String containerNo);

    @GetMapping("/api/containers/stats")
    Result<ContainerStats> stats();

    @PostMapping("/api/containers/admin/reset")
    Result<Map<String, Object>> reset();
}
