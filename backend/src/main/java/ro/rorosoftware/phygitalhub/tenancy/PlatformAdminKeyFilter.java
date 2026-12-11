package ro.rorosoftware.phygitalhub.tenancy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Protecție temporară pentru {@code /api/platform/**} (operațiunile echipei PhygitalHub, ex. crearea
 * unui tenant) până la autentificarea propriu-zisă: cere headerul {@code X-Platform-Key} egal cu
 * {@code PHYGITALHUB_PLATFORM_KEY}. Dacă cheia nu e configurată, endpoint-urile sunt închise.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class PlatformAdminKeyFilter extends OncePerRequestFilter {

    public static final String KEY_HEADER = "X-Platform-Key";

    private final byte[] expectedKey;

    public PlatformAdminKeyFilter(@Value("${phygitalhub.platform-key:}") String platformKey) {
        this.expectedKey = platformKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/platform/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String given = request.getHeader(KEY_HEADER);
        if (expectedKey.length == 0 || given == null
                || !MessageDigest.isEqual(expectedKey, given.getBytes(StandardCharsets.UTF_8))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(request, response);
    }
}
