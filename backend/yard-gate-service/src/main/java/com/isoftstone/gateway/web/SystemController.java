package com.isoftstone.gateway.web;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.system.InstanceView;
import com.isoftstone.common.dto.system.RouteView;
import com.isoftstone.common.dto.system.ServiceView;
import com.isoftstone.common.dto.system.SystemOverview;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemController {

    private final DiscoveryClient discoveryClient;
    private final RouteDefinitionLocator routeDefinitionLocator;

    @Value("${server.port:8081}")
    private int gatewayPort;

    @Value("${yard.mode:}")
    private String mode;

    @Value("${yard.expected-services:}")
    private String expectedServices;

    @GetMapping("/overview")
    public Mono<Result<SystemOverview>> overview() {
        List<ServiceView> services = new ArrayList<>();
        try {
            for (String name : discoveryClient.getServices().stream().sorted().toList()) {
                List<ServiceInstance> instances = discoveryClient.getInstances(name);
                List<InstanceView> views = instances.stream()
                        .sorted(Comparator.comparingInt(ServiceInstance::getPort))
                        .map(i -> InstanceView.builder()
                                .instanceId(i.getInstanceId())
                                .host(i.getHost())
                                .port(i.getPort())
                                .uri(i.getUri().toString())
                                .status("UP")
                                .build())
                        .toList();
                services.add(ServiceView.builder().name(name).instanceCount(views.size()).instances(views).build());
            }
        } catch (Exception ex) {
            // Nacos may be temporarily unreachable; return the gateway itself at least.
        }
        return routeDefinitionLocator.getRouteDefinitions()
                .map(this::toRoute)
                .collectList()
                .map(routes -> Result.success(SystemOverview.builder()
                        .gatewayPort(String.valueOf(gatewayPort))
                        .gatewayInstanceId("yard-gate-service:" + gatewayPort)
                        .timestamp(Instant.now().toString())
                        .mode(mode)
                        .expectedServices(expectedServices == null || expectedServices.isBlank()
                                ? List.of()
                                : java.util.Arrays.stream(expectedServices.split(","))
                                        .map(String::trim).filter(s -> !s.isEmpty()).toList())
                        .services(services)
                        .routes(routes)
                        .build()));
    }

    private RouteView toRoute(RouteDefinition definition) {
        String uri = definition.getUri().toString();
        String path = definition.getPredicates().stream()
                .filter(p -> "Path".equals(p.getName()))
                .flatMap(p -> p.getArgs().values().stream())
                .sorted()
                .reduce((a, b) -> a + ", " + b)
                .orElse("-");
        String predicate = definition.getPredicates().stream()
                .map(p -> "Path".equals(p.getName())
                        ? "Path " + String.join(", ", p.getArgs().values())
                        : p.getName() + " " + p.getArgs())
                .reduce((a, b) -> a + "; " + b).orElse("-");
        // A route whose id equals its lb:// target is the service itself.
        // The dashboard and governance ids point at the dispatch service, so
        // they are labelled as routes rather than as separate services.
        String kind = uri.equals("lb://" + definition.getId()) ? "service" : "route";
        return RouteView.builder()
                .id(definition.getId())
                .uri(uri)
                .predicate(predicate)
                .path(path)
                .kind(kind)
                .build();
    }
}
