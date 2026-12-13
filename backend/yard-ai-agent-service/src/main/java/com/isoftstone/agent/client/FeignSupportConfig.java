package com.isoftstone.agent.client;

import feign.Request;
import feign.RequestInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.concurrent.TimeUnit;

/**
 * Applies only to the Feign clients that reference it. Forwards the caller's
 * JWT and Accept-Language so tool calls keep the same identity and locale.
 */
public class FeignSupportConfig {

    @Bean
    public Request.Options feignRequestOptions() {
        return new Request.Options(2, TimeUnit.SECONDS, 16, TimeUnit.SECONDS, true);
    }

    @Bean
    public RequestInterceptor callerContextForwarder() {
        return template -> {
            RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
            if (attributes instanceof ServletRequestAttributes servletAttributes) {
                HttpServletRequest request = servletAttributes.getRequest();
                copyHeader(request, template, "Authorization");
                copyHeader(request, template, "Accept-Language");
                copyHeader(request, template, "X-User-Name");
            }
        };
    }

    private void copyHeader(HttpServletRequest request, feign.RequestTemplate template, String name) {
        String value = request.getHeader(name);
        if (value != null && !value.isBlank() && !template.headers().containsKey(name)) {
            template.header(name, value);
        }
    }
}
