package com.isoftstone.common.dto.driver;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DriverStats implements Serializable {
    private long total;
    private long available;
    private long onTrip;
    private long offDuty;
    private long suspended;
    private long qualificationExpired;
    private double averageRating;
    private int totalCapacity;
    private int activeLoads;
    private Integer instancePort;
    private String generatedAt;
}
