package com.dataclean.config;

import com.dataclean.dto.ApiResponse;
import com.dataclean.entity.UserAccount;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;

@Component
public class RbacInterceptor implements HandlerInterceptor {
    private final ObjectMapper mapper;

    public RbacInterceptor(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        UserAccount user = (UserAccount) request.getAttribute("currentUser");
        if (user == null) {
            return true;
        }
        if (allowed(user, request.getMethod(), request.getRequestURI())) {
            return true;
        }
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(mapper.writeValueAsString(ApiResponse.fail(403, "FORBIDDEN", "当前角色无权执行该操作")));
        return false;
    }

    private boolean allowed(UserAccount user, String method, String path) {
        String normalizedRole = "admin".equalsIgnoreCase(user.getUsername()) ? "SUPER_ADMIN" : normalizeRole(user.getRole());
        if ("SUPER_ADMIN".equals(normalizedRole) || "ADMIN".equals(normalizedRole)) {
            return true;
        }
        if (isOwnAccountOperation(method, path)) {
            return true;
        }
        if ("DATA_ANALYST".equals(normalizedRole)) {
            return dataAnalystAllowed(method, path);
        }
        if ("READONLY".equals(normalizedRole)) {
            return readOnlyAllowed(method, path);
        }
        if ("VISITOR".equals(normalizedRole)) {
            return visitorAllowed(method, path);
        }
        return false;
    }

    private boolean dataAnalystAllowed(String method, String path) {
        if (path.startsWith("/api/account/roles")) {
            return true;
        }
        if (path.startsWith("/api/system")) {
            return "GET".equalsIgnoreCase(method) && path.equals("/api/system/health");
        }
        return !path.startsWith("/api/account/users");
    }

    private boolean readOnlyAllowed(String method, String path) {
        if (!"GET".equalsIgnoreCase(method)) {
            return false;
        }
        if (path.equals("/api/dashboard") || path.equals("/api/system/health") || path.startsWith("/api/account/roles")) {
            return true;
        }
        if (path.equals("/api/files") || path.matches("/api/files/\\d+/(preview|profile|analysis|report|versions)")) {
            return true;
        }
        return false;
    }

    private boolean visitorAllowed(String method, String path) {
        if (!"GET".equalsIgnoreCase(method)) {
            return false;
        }
        if (path.equals("/api/dashboard") || path.equals("/api/system/health")) {
            return true;
        }
        return path.equals("/api/files") || path.matches("/api/files/\\d+/(preview|profile)");
    }

    private boolean isOwnAccountOperation(String method, String path) {
        if ("GET".equalsIgnoreCase(method) && path.equals("/api/account/me")) {
            return true;
        }
        if ("PUT".equalsIgnoreCase(method) && path.equals("/api/account/me")) {
            return true;
        }
        return "PUT".equalsIgnoreCase(method) && path.equals("/api/account/password");
    }

    private String normalizeRole(String role) {
        String value = role == null ? "" : role.trim().toUpperCase();
        if ("ADMIN".equals(value)) {
            return "SUPER_ADMIN";
        }
        if ("SUPER_ADMIN".equals(value) || "DATA_ANALYST".equals(value) || "READONLY".equals(value) || "VISITOR".equals(value)) {
            return value;
        }
        return "DATA_ANALYST";
    }
}
