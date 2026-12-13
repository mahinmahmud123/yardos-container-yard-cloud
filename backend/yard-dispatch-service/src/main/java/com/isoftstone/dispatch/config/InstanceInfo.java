package com.isoftstone.dispatch.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Data
@Component
public class InstanceInfo {
    @Value("${spring.application.name:yard-dispatch-service}")
    private String applicationName;

    @Value("${server.port:8083}")
    private int port;

    public String instanceId() {
        return applicationName + "-" + port;
    }
}
