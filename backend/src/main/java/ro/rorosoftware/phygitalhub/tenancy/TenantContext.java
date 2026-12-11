package ro.rorosoftware.phygitalhub.tenancy;

import java.util.Optional;
import java.util.UUID;

/**
 * Tenantul (firma client B2B) al cererii curente.
 * Setat de {@link TenantResolverFilter} la începutul cererii și curățat la final.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(UUID tenantId) {
        CURRENT.set(tenantId);
    }

    public static Optional<UUID> get() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static UUID require() {
        return get().orElseThrow(() -> new IllegalStateException("Nu există tenant în contextul cererii"));
    }

    public static void clear() {
        CURRENT.remove();
    }
}
