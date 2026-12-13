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
public class RouteView implements Serializable {
    private String id;
    private String uri;
    private String predicate;
    /** The plain path pattern, for example /api/auth/**. */
    private String path;
    /** "service" when the route id matches its target, otherwise "route". */
    private String kind;
}
