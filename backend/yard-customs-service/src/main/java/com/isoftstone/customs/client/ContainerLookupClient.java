package com.isoftstone.customs.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.container.ContainerView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "yard-container-service", configuration = CustomsFeignConfig.class)
public interface ContainerLookupClient {

    @GetMapping("/api/containers/{containerNo}")
    Result<ContainerView> get(@PathVariable("containerNo") String containerNo);
}
