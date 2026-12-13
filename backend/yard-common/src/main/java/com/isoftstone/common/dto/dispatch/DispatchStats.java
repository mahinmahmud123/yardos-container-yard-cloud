package com.isoftstone.common.dto.dispatch;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispatchStats implements Serializable {
    private long total;
    private long confirmed;
    private long completed;
    private long cancelled;
    private long todayCount;
    private BigDecimal totalFee;
    private BigDecimal averageFee;
    private Integer instancePort;
    private String generatedAt;
}
