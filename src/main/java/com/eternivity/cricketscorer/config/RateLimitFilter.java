package com.eternivity.cricketscorer.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Caps state-changing requests per client address per minute. Counters are cleared every minute.
 * Behind Cloudflare every request arrives from the local tunnel, so production names the header that
 * holds the visitor's address. Only set it when that proxy is the sole way in, as clients could fake it.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final int writesPerMinute;
    private final String clientIpHeader;
    private final Map<String, AtomicInteger> counts = new ConcurrentHashMap<>();

    public RateLimitFilter(@Value("${app.rate-limit.writes-per-minute:300}") int writesPerMinute,
                           @Value("${app.rate-limit.client-ip-header:}") String clientIpHeader) {
        this.writesPerMinute = writesPerMinute;
        this.clientIpHeader = clientIpHeader;
    }

    private String client(HttpServletRequest request) {
        String forwarded = clientIpHeader.isBlank() ? null : request.getHeader(clientIpHeader);
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.trim();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String method = request.getMethod();
        boolean write = !"GET".equals(method) && !"HEAD".equals(method) && !"OPTIONS".equals(method);
        if (write && counts.computeIfAbsent(client(request), ignored -> new AtomicInteger())
                .incrementAndGet() > writesPerMinute) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", "60");
            return;
        }
        chain.doFilter(request, response);
    }

    @Scheduled(fixedRate = 60_000)
    void reset() {
        counts.clear();
    }
}
