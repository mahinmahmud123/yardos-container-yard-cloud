package com.isoftstone.customs.client;

import feign.Request;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/** Notifications are best effort; the customs gate must never wait on a bell. */
public class NotificationFeignConfig {

    @Bean
    public Request.Options notificationFeignOptions() {
        return new Request.Options(1, TimeUnit.SECONDS, 2, TimeUnit.SECONDS, true);
    }
}
