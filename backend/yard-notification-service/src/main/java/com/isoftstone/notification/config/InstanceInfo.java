package com.isoftstone.notification.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class InstanceInfo {

    @Value("${server.port:8091}")
    private int port;

    public int getPort() {
        return port;
    }

    public String instanceId() {
        return "yard-notification-service:" + port;
    }
}
