package com.isoftstone.common.dto.system;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstanceView implements Serializable {
    private String instanceId;
    private String host;
    private int port;
    private String uri;
    private String status;
}
