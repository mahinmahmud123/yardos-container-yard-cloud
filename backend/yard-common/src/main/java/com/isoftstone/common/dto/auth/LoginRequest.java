package com.isoftstone.common.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank(message = "is required")
    private String username;

    @NotBlank(message = "is required")
    private String password;
}
