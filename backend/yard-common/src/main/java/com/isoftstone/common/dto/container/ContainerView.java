package com.isoftstone.common.dto.container;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContainerView implements Serializable {
    private Long id;
    private String containerNo;
    private String size;
    private String type;
    private Integer weightKg;
    private Integer maxWeightKg;
    private String yardBay;
    private String status;
    private String owner;
    private String cargoDescription;
    private String sealNo;
    private String bookingNo;
    private BigDecimal clearanceMeters;
    private LocalDateTime arrivalTime;
    private LocalDateTime departureTime;
    private Integer instancePort;
    private LocalDateTime updatedAt;
}
