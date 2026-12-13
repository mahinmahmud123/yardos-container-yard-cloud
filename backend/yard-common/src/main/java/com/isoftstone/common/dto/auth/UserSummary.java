package com.isoftstone.common.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSummary implements Serializable {
    private String username;
    private String displayName;
    private String role;
    private String depot;
    private String lastLoginAt;
}
