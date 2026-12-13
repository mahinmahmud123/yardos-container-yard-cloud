package com.isoftstone.dispatch.client;

import feign.Request;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * Best-effort audit calls must never hold up dispatch, so they get a shorter
 * timeout than the blocking business clients.
 */
public class AuditFeignConfig {

    @Bean
    public Request.Options auditFeignOptions() {
        return new Request.Options(1, TimeUnit.SECONDS, 2, TimeUnit.SECONDS, true);
    }
}
