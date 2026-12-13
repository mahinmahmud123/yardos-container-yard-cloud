package com.isoftstone.common.dto.dispatch;

import com.isoftstone.common.dto.billing.BillingChargeView;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.common.dto.driver.DriverView;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispatchResult implements Serializable {
    private DispatchOrderView order;
    private ContainerView container;
    private DriverView driver;
    private BillingChargeView billingCharge;
    private Integer containerServicePort;
    private Integer driverServicePort;
    private Integer billingServicePort;
    private Integer customsServicePort;
    private String customsStatus;
    private Integer dispatchServicePort;
    private long elapsedMs;
    private String governance;
    private String message;
}
