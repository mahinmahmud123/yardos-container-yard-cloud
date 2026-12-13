package com.isoftstone.driver.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Data
@Component
public class InstanceInfo {
    @Value("${spring.application.name:yard-driver-service}")
    private String applicationName;

    @Value("${server.port:8084}")
    private int port;

    public String instanceId() {
        return applicationName + "-" + port;
    }
}
