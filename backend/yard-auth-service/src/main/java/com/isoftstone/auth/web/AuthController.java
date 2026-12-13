package com.isoftstone.auth.web;

import com.isoftstone.auth.service.AuthService;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.auth.LoginRequest;
import com.isoftstone.common.dto.auth.LoginResponse;
import com.isoftstone.common.dto.auth.UserSummary;
import com.isoftstone.common.exception.BizException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Value("${server.port:8085}")
    private int port;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }

    @GetMapping("/me")
    public Result<UserSummary> me(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return Result.success(authService.me(resolveBearer(authorization)));
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-auth-service");
        data.put("port", port);
        data.put("timestamp", Instant.now().toString());
        data.put("tokenAlgorithm", "HS256");
        return Result.success(data);
    }

    private String resolveBearer(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw BizException.unauthorized("Authorization: Bearer <token> is required");
        }
        return authorization.substring(7).trim();
    }
}
