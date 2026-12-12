package ro.rorosoftware.phygitalhub.identity;

import java.util.Arrays;
import java.util.Optional;

import org.springframework.stereotype.Component;

import ro.rorosoftware.phygitalhub.tenancy.PlatformModule;
import ro.rorosoftware.phygitalhub.tenancy.TenantContext;
import ro.rorosoftware.phygitalhub.tenancy.TenantRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifică rolul utilizatorului curent în firma curentă. Folosit în {@code @PreAuthorize}, ex.
 * {@code @PreAuthorize("@tenantAccess.hasRole('OWNER')")}. Echipa platformei are acces de OWNER la orice firmă
 * (suport).
 */
@Component("tenantAccess")
public class TenantAccess {

    private final TenantMembershipRepository memberships;
    private final TenantRepository tenants;

    public TenantAccess(TenantMembershipRepository memberships, TenantRepository tenants) {
        this.memberships = memberships;
        this.tenants = tenants;
    }

    /**
     * Modulul e activ pentru firma curentă (un modul neplătit e blocat și pe server, nu doar ascuns).
     * O firmă suspendată nu are niciun modul activ.
     */
    @Transactional(readOnly = true)
    public boolean moduleEnabled(String module) {
        PlatformModule m = PlatformModule.valueOf(module);
        return TenantContext.get().flatMap(tenants::findById).map(t -> t.isActive() && t.hasModule(m)).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean tenantActive() {
        return TenantContext.get().flatMap(tenants::findById).map(t -> t.isActive()).orElse(false);
    }

    @Transactional(readOnly = true)
    public Optional<MembershipRole> currentRole() {
        if (CurrentUser.isPlatformAdmin()) {
            return Optional.of(MembershipRole.OWNER);
        }
        return CurrentUser.id().flatMap(memberships::findByUserId).map(TenantMembership::getRole);
    }

    /** Are unul dintre rolurile date. */
    public boolean hasRole(String... roles) {
        return currentRole().map(r -> Arrays.asList(roles).contains(r.name())).orElse(false);
    }

    /** Orice rol în firmă (inclusiv client). */
    public boolean isMember() {
        return currentRole().isPresent();
    }
}
