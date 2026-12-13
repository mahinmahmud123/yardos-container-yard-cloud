package com.isoftstone.agent.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.container.ContainerView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "yard-container-service", configuration = FeignSupportConfig.class)
public interface ContainerClient {

    @GetMapping("/api/containers")
    Result<List<ContainerView>> list();

    @GetMapping("/api/containers/{containerNo}")
    Result<ContainerView> get(@PathVariable("containerNo") String containerNo);
}
