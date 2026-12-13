package com.isoftstone.customs.client;

import feign.Request;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * Intentionally not annotated with @Configuration so it only applies to the
 * Feign clients that reference it.
 */
public class CustomsFeignConfig {

    @Bean
    public Request.Options customsFeignOptions() {
        return new Request.Options(2, TimeUnit.SECONDS, 5, TimeUnit.SECONDS, true);
    }
}
