package com.scaleurl.ratelimit;

import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class CreateUrlRateLimitInterceptor implements HandlerInterceptor {

    private final ObjectProvider<RateLimiter> rateLimiters;
    private final RateLimitProperties properties;
    private final Set<String> trustedProxies;

    /**
     * The limiter is optional so MVC slices that do not load Redis can still start.
     * The API process always has a {@link RedisRateLimiter}.
     */
    public CreateUrlRateLimitInterceptor(ObjectProvider<RateLimiter> rateLimiters, RateLimitProperties properties) {
        this.rateLimiters = rateLimiters;
        this.properties = properties;
        this.trustedProxies = Set.copyOf(properties.trustedProxyAddresses());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        RateLimiter rateLimiter = rateLimiters.getIfAvailable();
        if (!properties.enabled() || rateLimiter == null || !appliesTo(request)) {
            return true;
        }
        RateLimitDecision decision = rateLimiter.acquire(ClientAddresses.resolve(request, trustedProxies));
        if (!decision.allowed()) {
            throw new RateLimitedException(decision.retryAfter());
        }
        return true;
    }

    static boolean appliesTo(HttpServletRequest request) {
        if (request.getMethod() == null || !"POST".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        String path = pathWithinApplication(request);
        return "/api/v1/urls".equals(path) || "/api/v1/urls/".equals(path);
    }

    private static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI() == null ? "" : request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }
}
