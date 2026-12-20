package com.eternivity.cricketscorer.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RateLimitFilterTest {

    /** Sends one write from the tunnel's address, as Cloudflare would, and returns the status. */
    private static int post(RateLimitFilter filter, String visitor) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/matches");
        request.setRemoteAddr("127.0.0.1");
        if (visitor != null) request.addHeader("CF-Connecting-IP", visitor);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void countsEachVisitorSeparatelyBehindCloudflare() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(2, "CF-Connecting-IP");
        assertEquals(200, post(filter, "203.0.113.1"));
        assertEquals(200, post(filter, "203.0.113.1"));
        assertEquals(429, post(filter, "203.0.113.1"));
        assertEquals(200, post(filter, "203.0.113.2"));
    }

    @Test
    void ignoresTheHeaderUnlessConfigured() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(2, "");
        assertEquals(200, post(filter, "203.0.113.1"));
        assertEquals(200, post(filter, "203.0.113.2"));
        assertEquals(429, post(filter, "203.0.113.3"));
    }
}
