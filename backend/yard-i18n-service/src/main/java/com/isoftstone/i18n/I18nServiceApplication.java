package com.isoftstone.i18n;

import com.isoftstone.common.exception.GlobalExceptionHandler;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.isoftstone.i18n.client")
@MapperScan("com.isoftstone.i18n.mapper")
@Import(GlobalExceptionHandler.class)
public class I18nServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(I18nServiceApplication.class, args);
    }
}
