package com.isoftstone.customs;

import com.isoftstone.common.exception.GlobalExceptionHandler;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.isoftstone.customs.client")
@MapperScan("com.isoftstone.customs.mapper")
@Import(GlobalExceptionHandler.class)
public class CustomsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomsServiceApplication.class, args);
    }
}
