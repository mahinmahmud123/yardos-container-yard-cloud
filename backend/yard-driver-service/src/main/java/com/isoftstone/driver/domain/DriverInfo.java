package com.isoftstone.driver.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("driver_info")
public class DriverInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String driverCode;
    private String name;
    private String phone;
    private String licenseNo;
    private String licenseClass;
    private LocalDate qualificationExpiry;
    private String status;
    /** Optimistic-lock counter. A stale writer updates zero rows. */
    @Version
    private Integer version;
    private String truckPlate;
    private String truckType;
    private Integer maxLoads;
    private Integer activeLoads;
    private BigDecimal rating;
    private Integer totalTrips;
    private String homeDepot;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
