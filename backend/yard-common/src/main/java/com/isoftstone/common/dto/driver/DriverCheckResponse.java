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
public class DriverCheckResponse implements Serializable {
    private boolean allowed;
    private String reason;
    private String reasonCode;
    private DriverView driver;
    private Integer instancePort;
    private String checkedAt;
}
