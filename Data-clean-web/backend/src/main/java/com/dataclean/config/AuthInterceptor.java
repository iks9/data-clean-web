package com.dataclean.config;

import com.dataclean.dto.ApiResponse;
import com.dataclean.entity.UserAccount;
import com.dataclean.repository.UserAccountRepository;
import com.dataclean.service.AuthTokenService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final UserAccountRepository userRepository;
    private final AuthTokenService tokenService;
    private final ObjectMapper mapper;

    public AuthInterceptor(UserAccountRepository userRepository, AuthTokenService tokenService, ObjectMapper mapper) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.mapper = mapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            writeUnauthorized(response, "请先登录后再访问");
            return false;
        }
        String token = header.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            writeUnauthorized(response, "请先登录后再访问");
            return false;
        }
        Optional<UserAccount> user = userRepository.findByApiTokenHash(tokenService.hashToken(token));
        if (!user.isPresent()) {
            writeUnauthorized(response, "登录已失效，请重新登录");
            return false;
        }
        RequestUserContext.setUsername(user.get().getUsername());
        request.setAttribute("currentUser", user.get());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        RequestUserContext.clear();
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(mapper.writeValueAsString(ApiResponse.fail(401, "UNAUTHORIZED", message)));
    }
}
