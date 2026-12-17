package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.config.AppProperties;
import com.echo.workorder.dto.LoginRequest;
import com.echo.workorder.dto.LoginResponse;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.SessionMapper;
import com.echo.workorder.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserMapper userMapper;
    private final SessionMapper sessionMapper;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public LoginResponse login(LoginRequest request) {
        User user = userMapper.findByUsername(request.getUsername().trim());
        if (user == null || !Boolean.TRUE.equals(user.getActive())
                || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw BusinessException.unauthorized("账号或密码不正确");
        }
        sessionMapper.purgeExpired();
        String token = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();
        sessionMapper.insert(token, user.getId(), now.plusHours(properties.getSessionHours()), now);
        return new LoginResponse(token, user);
    }

    public void logout(String token) {
        if (token != null && !token.trim().isEmpty()) {
            sessionMapper.delete(token.trim());
        }
    }
}
