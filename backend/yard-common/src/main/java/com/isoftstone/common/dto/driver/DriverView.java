package com.isoftstone.common.dto.driver;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DriverView implements Serializable {
    private Long id;
    private String driverCode;
    private String name;
    private String phone;
    private String licenseNo;
    private String licenseClass;
    private LocalDate qualificationExpiry;
    private String status;
    private String truckPlate;
    private String truckType;
    private Integer maxLoads;
    private Integer activeLoads;
    private BigDecimal rating;
    private Integer totalTrips;
    private String homeDepot;
    private Integer instancePort;
    private LocalDateTime updatedAt;
}
