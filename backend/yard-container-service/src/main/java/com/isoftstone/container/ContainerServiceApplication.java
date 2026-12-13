package com.isoftstone.container;

import com.isoftstone.common.exception.GlobalExceptionHandler;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@EnableDiscoveryClient
@MapperScan("com.isoftstone.container.mapper")
@Import(GlobalExceptionHandler.class)
public class ContainerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContainerServiceApplication.class, args);
    }
}
