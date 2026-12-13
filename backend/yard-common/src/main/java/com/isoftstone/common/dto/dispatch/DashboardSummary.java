package com.isoftstone.common.dto.dispatch;

import com.isoftstone.common.dto.container.ContainerStats;
import com.isoftstone.common.dto.driver.DriverStats;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummary implements Serializable {
    private ContainerStats containerStats;
    private DriverStats driverStats;
    private DispatchStats dispatchStats;
    private List<DispatchOrderView> recentOrders;
    private Integer dispatchInstancePort;
    private String generatedAt;
}
