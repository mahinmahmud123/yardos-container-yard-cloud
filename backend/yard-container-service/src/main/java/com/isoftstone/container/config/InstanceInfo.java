package com.isoftstone.container.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Data
@Component
public class InstanceInfo {
    @Value("${spring.application.name:yard-container-service}")
    private String applicationName;

    @Value("${server.port:8080}")
    private int port;

    public String instanceId() {
        return applicationName + "-" + port;
    }
}
