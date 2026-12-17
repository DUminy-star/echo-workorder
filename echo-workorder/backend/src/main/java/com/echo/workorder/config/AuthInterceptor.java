package com.echo.workorder.config;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.UserContext;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.SessionMapper;
import com.echo.workorder.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {
    private final SessionMapper sessionMapper;
    private final UserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            throw BusinessException.unauthorized("请先登录后再操作");
        }
        String token = header.substring(7).trim();
        if (token.isEmpty()) {
            throw BusinessException.unauthorized("请先登录后再操作");
        }
        Long userId = sessionMapper.findUserId(token);
        if (userId == null) {
            throw BusinessException.unauthorized("登录状态已过期，请重新登录");
        }
        User user = userMapper.findById(userId);
        if (user == null || !Boolean.TRUE.equals(user.getActive())) {
            throw BusinessException.unauthorized("账号不可用，请联系管理员");
        }
        UserContext.set(user);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}
