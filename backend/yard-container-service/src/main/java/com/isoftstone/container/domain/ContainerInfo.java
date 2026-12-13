package com.isoftstone.container.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("container_info")
public class ContainerInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String containerNo;
    private String size;
    private String type;
    private Integer weightKg;
    private Integer maxWeightKg;
    private String yardBay;
    /** Optimistic-lock counter. A stale writer updates zero rows. */
    @Version
    private Integer version;
    private String status;
    private String owner;
    private String cargoDescription;
    private String sealNo;
    private String bookingNo;
    private BigDecimal clearanceMeters;
    private LocalDateTime arrivalTime;
    private LocalDateTime departureTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
