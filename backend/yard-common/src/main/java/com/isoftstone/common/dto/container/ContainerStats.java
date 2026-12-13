package com.isoftstone.common.dto.container;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContainerStats implements Serializable {
    private long total;
    private long inYard;
    private long reserved;
    private long dispatched;
    private long maintenance;
    private long availableForDispatch;
    private int capacity;
    private double utilizationPct;
    private Integer instancePort;
    private String generatedAt;
}
