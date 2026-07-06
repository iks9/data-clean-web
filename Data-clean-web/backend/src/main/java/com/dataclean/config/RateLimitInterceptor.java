package com.dataclean.config;

import com.dataclean.dto.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<String, WindowCounter>();
    private final ObjectMapper mapper;

    public RateLimitInterceptor(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        RateRule rule = ruleFor(request);
        if (rule == null) {
            return true;
        }
        String username = RequestUserContext.getUsername();
        String key = (username == null ? "anonymous" : username) + ":" + rule.name;
        long now = Instant.now().toEpochMilli();
        WindowCounter counter = counters.computeIfAbsent(key, k -> new WindowCounter(now));
        synchronized (counter) {
            if (now - counter.windowStartedAt >= rule.windowMillis) {
                counter.windowStartedAt = now;
                counter.count = 0;
            }
            counter.count++;
            if (counter.count > rule.maxRequests) {
                writeLimited(response, rule.maxRequests);
                return false;
            }
        }
        return true;
    }

    private RateRule ruleFor(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if ("POST".equalsIgnoreCase(method) && path.equals("/api/files/upload/batch")) {
            return new RateRule("UPLOAD_BATCH", 4, 60000);
        }
        if ("POST".equalsIgnoreCase(method) && path.equals("/api/files/upload")) {
            return new RateRule("UPLOAD", 20, 60000);
        }
        if ("POST".equalsIgnoreCase(method) && path.matches("/api/files/\\d+/clean(/async)?")) {
            return new RateRule("CLEAN", 8, 60000);
        }
        if ("POST".equalsIgnoreCase(method) && path.contains("/export") && path.endsWith("/async")) {
            return new RateRule("EXPORT", 12, 60000);
        }
        if ("DELETE".equalsIgnoreCase(method) && path.startsWith("/api/files")) {
            return new RateRule("DELETE_FILE", 10, 60000);
        }
        if ("GET".equalsIgnoreCase(method) && path.contains("/export")) {
            return new RateRule("EXPORT", 12, 60000);
        }
        if ("POST".equalsIgnoreCase(method) && path.equals("/api/system/recalculate")) {
            return new RateRule("RECALCULATE", 4, 60000);
        }
        if ("PUT".equalsIgnoreCase(method) && path.equals("/api/account/password")) {
            return new RateRule("CHANGE_PASSWORD", 5, 60000);
        }
        if ("PUT".equalsIgnoreCase(method) && path.equals("/api/account/me")) {
            return new RateRule("UPDATE_ACCOUNT", 20, 60000);
        }
        return null;
    }

    private void writeLimited(HttpServletResponse response, int maxRequests) throws Exception {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(mapper.writeValueAsString(ApiResponse.fail(429, "RATE_LIMITED", "操作过于频繁，请稍后再试。当前接口每分钟最多允许 " + maxRequests + " 次。")));
    }

    @Scheduled(fixedDelay = 600000)
    public void cleanupExpiredCounters() {
        long now = Instant.now().toEpochMilli();
        for (Map.Entry<String, WindowCounter> entry : counters.entrySet()) {
            WindowCounter counter = entry.getValue();
            if (now - counter.windowStartedAt > 300000) {
                counters.remove(entry.getKey(), counter);
            }
        }
    }

    private static class WindowCounter {
        private long windowStartedAt;
        private int count;

        private WindowCounter(long windowStartedAt) {
            this.windowStartedAt = windowStartedAt;
        }
    }

    private static class RateRule {
        private final String name;
        private final int maxRequests;
        private final long windowMillis;

        private RateRule(String name, int maxRequests, long windowMillis) {
            this.name = name;
            this.maxRequests = maxRequests;
            this.windowMillis = windowMillis;
        }
    }
}
