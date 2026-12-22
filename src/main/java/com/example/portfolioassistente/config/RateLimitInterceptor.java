package com.example.portfolioassistente.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static class Window {
        volatile long start;
        int count;
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicBoolean cleaning = new AtomicBoolean(false);
    private final int maxRequests;
    private final long windowMs;

    public RateLimitInterceptor(@Value("${app.rate-limit.max-requests:10}") int maxRequests,
                                @Value("${app.rate-limit.window-seconds:60}") long windowSeconds) {
        this.maxRequests = maxRequests;
        this.windowMs = windowSeconds * 1000;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
        if (isAllowed(resolveClientIp(request))) {
            return true;
        }
        response.setStatus(429);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"reply\":\"Muitas perguntas em pouco tempo. Aguarde um minuto e tente de novo.\"}");
        return false;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private boolean isAllowed(String ip) {
        long now = System.currentTimeMillis();
        if (windows.size() > 10_000 && cleaning.compareAndSet(false, true)) {
            try {
                windows.entrySet().removeIf(e -> now - e.getValue().start > windowMs);
            } finally {
                cleaning.set(false);
            }
        }
        Window w = windows.computeIfAbsent(ip, k -> new Window());
        synchronized (w) {
            if (now - w.start >= windowMs) {
                w.start = now;
                w.count = 0;
            }
            w.count++;
            return w.count <= maxRequests;
        }
    }
}