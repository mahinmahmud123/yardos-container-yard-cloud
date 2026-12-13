package com.isoftstone.dispatch.client;

import feign.Logger;
import feign.Request;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * Note: this class is intentionally NOT annotated with @Configuration so it is
 * only applied to the Feign clients that reference it explicitly.
 */
public class FeignSupportConfig {

    @Bean
    public Request.Options feignRequestOptions() {
        return new Request.Options(3, TimeUnit.SECONDS, 20, TimeUnit.SECONDS, true);
    }

    @Bean
    public Logger.Level feignLoggerLevel() {
        return Logger.Level.BASIC;
    }
}
