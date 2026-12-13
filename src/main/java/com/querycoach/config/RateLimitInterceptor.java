package com.querycoach.config;

import com.querycoach.service.RateLimiterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Applies per-IP rate limiting to query endpoints.
 * Relies on Spring Boot's ForwardedHeaderFilter (server.forward-headers-strategy=framework)
 * so request.getRemoteAddr() reflects the trusted client IP without manually trusting raw headers.
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiterService rateLimiterService;

    public RateLimitInterceptor(RateLimiterService rateLimiterService) {
        this.rateLimiterService = rateLimiterService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String clientIp = request.getRemoteAddr();
        if ("/api/query/run".equals(request.getRequestURI())) {
            rateLimiterService.checkRunLimit(clientIp);
        } else {
            rateLimiterService.checkAiLimit(clientIp);
        }
        return true;
    }
}
