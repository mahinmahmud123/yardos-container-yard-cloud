package com.isoftstone.audit.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class InstanceInfo {

    @Value("${server.port:8088}")
    private int port;

    public int getPort() {
        return port;
    }

    public String instanceId() {
        return "yard-audit-service:" + port;
    }
}
