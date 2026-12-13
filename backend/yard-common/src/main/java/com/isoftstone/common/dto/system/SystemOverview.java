package com.isoftstone.common.dto.system;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemOverview implements Serializable {
    private String gatewayPort;
    private String gatewayInstanceId;
    private String timestamp;
    private String mode;
    private List<String> expectedServices;
    private List<ServiceView> services;
    private List<RouteView> routes;
}
