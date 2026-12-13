package com.isoftstone.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.isoftstone.auth.domain.YardUser;
import com.isoftstone.auth.mapper.YardUserMapper;
import com.isoftstone.common.api.ResultCode;
import com.isoftstone.common.dto.auth.LoginRequest;
import com.isoftstone.common.dto.auth.LoginResponse;
import com.isoftstone.common.dto.auth.UserSummary;
import com.isoftstone.common.exception.BizException;
import com.isoftstone.common.security.AuthUser;
import com.isoftstone.common.security.JwtUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final YardUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    @Value("${server.port:8085}")
    private int port;

    @Transactional
    public LoginResponse login(LoginRequest request) {
        YardUser user = userMapper.selectOne(new LambdaQueryWrapper<YardUser>()
                .eq(YardUser::getUsername, request.getUsername().trim().toLowerCase()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw BizException.unauthorized("Invalid username or password");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new BizException(ResultCode.FORBIDDEN.getCode(), "Operator account is " + user.getStatus());
        }
        user.setLastLoginAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        AuthUser authUser = AuthUser.builder()
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .role(user.getRole())
                .depot(user.getDepot())
                .build();
        String token = jwtUtils.generate(authUser);
        log.info("Operator {} logged in via auth instance {}", user.getUsername(), port);
        return LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(jwtUtils.getExpirationMillis() / 1000)
                .user(toSummary(user))
                .issuedBy("yard-auth-service:" + port)
                .build();
    }

    public UserSummary me(String token) {
        AuthUser authUser;
        try {
            authUser = jwtUtils.parse(token);
        } catch (Exception ex) {
            throw BizException.unauthorized("Invalid or expired JWT");
        }
        YardUser user = userMapper.selectOne(new LambdaQueryWrapper<YardUser>()
                .eq(YardUser::getUsername, authUser.getUsername()));
        if (user == null) {
            throw BizException.unauthorized("Operator no longer exists");
        }
        return toSummary(user);
    }

    private UserSummary toSummary(YardUser user) {
        return UserSummary.builder()
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .role(user.getRole())
                .depot(user.getDepot())
                .lastLoginAt(user.getLastLoginAt() == null ? null
                        : user.getLastLoginAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }
}
