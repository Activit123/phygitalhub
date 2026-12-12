package ro.rorosoftware.phygitalhub.tenancy;

import java.io.IOException;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Găsește tenantul fiecărei cereri {@code /api/**} (în afară de {@code /api/platform/**} și {@code /api/auth/**}):
 * mai întâi din headerul {@code X-Tenant}, altfel din subdomeniu
 * ({@code <slug>.<phygitalhub.base-domain>}). Tenant necunoscut sau suspendat: 404.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class TenantResolverFilter extends OncePerRequestFilter {

    public static final String TENANT_HEADER = "X-Tenant";

    private final TenantRepository tenants;
    private final String baseDomain;

    public TenantResolverFilter(TenantRepository tenants,
                                @Value("${phygitalhub.base-domain:}") String baseDomain) {
        this.tenants = tenants;
        this.baseDomain = baseDomain;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/") || path.startsWith("/api/platform/") || path.startsWith("/api/auth/")
                || path.equals("/api/plans");
    }

    private static final java.util.Set<String> ALLOWED_WHEN_INACTIVE =
            java.util.Set.of("/api/tenant/config", "/api/tenant/settings", "/api/me");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<String> slug = slugFrom(request);
        if (slug.isEmpty()) {
            reject(response, HttpStatus.BAD_REQUEST, "Lipsește tenantul (header " + TENANT_HEADER + " sau subdomeniu)");
            return;
        }
        Optional<Tenant> tenant = tenants.findBySlug(slug.get());
        if (tenant.isEmpty()) {
            reject(response, HttpStatus.NOT_FOUND, "Tenant necunoscut sau inactiv");
            return;
        }
        if (!tenant.get().isActive() && !ALLOWED_WHEN_INACTIVE.contains(request.getRequestURI())
                && !request.getRequestURI().startsWith("/api/tenant/plan-requests")) {
            // O firmă suspendată își poate vedea doar starea și abonamentul (ca să ceară reactivarea).
            reject(response, HttpStatus.FORBIDDEN, "Firma este suspendată");
            return;
        }
        TenantContext.set(tenant.get().getId());
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    Optional<String> slugFrom(HttpServletRequest request) {
        String header = request.getHeader(TENANT_HEADER);
        if (header != null && !header.isBlank()) {
            return Optional.of(header.trim().toLowerCase());
        }
        String host = request.getServerName();
        if (!baseDomain.isBlank() && host != null) {
            String suffix = "." + baseDomain.toLowerCase();
            String h = host.toLowerCase();
            if (h.endsWith(suffix) && h.length() > suffix.length()) {
                String sub = h.substring(0, h.length() - suffix.length());
                if (!sub.contains(".")) {
                    return Optional.of(sub);
                }
            }
        }
        return Optional.empty();
    }

    private static void reject(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
