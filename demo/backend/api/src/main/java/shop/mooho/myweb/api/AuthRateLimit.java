package shop.mooho.myweb.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.web.filter.OncePerRequestFilter;

/** Use the container-resolved client address. Caddy replaces incoming X-Forwarded-For. */
final class AuthRateLimit extends OncePerRequestFilter {
    private final Map<String, Window> windows = new HashMap<>();
    private record Window(long start, int count) {}
    private synchronized boolean allow(String key) {
        long now = System.currentTimeMillis();
        windows.entrySet().removeIf(e -> now - e.getValue().start() >= 60_000);
        if (!windows.containsKey(key) && windows.size() >= 10_000) return false;
        Window old = windows.getOrDefault(key, new Window(now, 0));
        windows.put(key, new Window(old.start(), old.count() + 1));
        return old.count() < 30;
    }
    @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
        throws ServletException, IOException {
        if (req.getMethod().equals("POST") && req.getRequestURI().startsWith("/api/v1/auth/")
            && !req.getRequestURI().endsWith("/logout") && !allow(req.getRemoteAddr())) {
            res.setStatus(429); res.setHeader("Retry-After", "60"); res.setContentType("application/json");
            res.getWriter().write("{\"code\":\"RATE_LIMITED\"}"); return;
        }
        chain.doFilter(req, res);
    }
}
