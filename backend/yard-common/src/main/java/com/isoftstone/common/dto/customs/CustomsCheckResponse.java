package com.isoftstone.common.dto.customs;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomsCheckResponse implements Serializable {
    private boolean allowed;
    private String reason;
    private String reasonCode;
    private String containerNo;
    private String status;
    private Double clearanceMeters;
    private Double requiredClearance;
    private Integer instancePort;
    private String checkedAt;
}
