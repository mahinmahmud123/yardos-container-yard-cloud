package com.isoftstone.i18n.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class InstanceInfo {

    @Value("${server.port:8090}")
    private int port;

    public int getPort() {
        return port;
    }

    public String instanceId() {
        return "yard-i18n-service:" + port;
    }
}
