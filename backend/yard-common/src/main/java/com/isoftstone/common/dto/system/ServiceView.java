package com.isoftstone.common.dto.system;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceView implements Serializable {
    private String name;
    private int instanceCount;
    private List<InstanceView> instances;
}
