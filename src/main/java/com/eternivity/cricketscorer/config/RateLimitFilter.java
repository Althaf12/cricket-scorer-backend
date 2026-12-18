package com.eternivity.cricketscorer.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!request.getMethod().equals("GET")) {
            String key = request.getRemoteAddr() + ":" + request.getRequestURI();
            Window window = windows.computeIfAbsent(key, ignored -> new Window(Instant.now().getEpochSecond(), 0));
            long now = Instant.now().getEpochSecond();
            if (now - window.startedAt >= 60) {
                window.startedAt = now;
                window.count = 0;
            }
            window.count++;
            if (window.count > 120) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private static class Window {
        private long startedAt;
        private int count;

        private Window(long startedAt, int count) {
            this.startedAt = startedAt;
            this.count = count;
        }
    }
}
