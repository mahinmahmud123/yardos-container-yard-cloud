package com.isoftstone.billing.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Data
@Component
public class InstanceInfo {
    @Value("${spring.application.name:yard-billing-service}")
    private String applicationName;

    @Value("${server.port:8087}")
    private int port;

    public String instanceId() {
        return applicationName + "-" + port;
    }
}
