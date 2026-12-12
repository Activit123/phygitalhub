package ro.rorosoftware.phygitalhub.identity;

import java.util.Arrays;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifică rolul utilizatorului curent în firma curentă. Folosit în {@code @PreAuthorize}, ex.
 * {@code @PreAuthorize("@tenantAccess.hasRole('OWNER')")}. Echipa platformei are acces de OWNER la orice firmă
 * (suport).
 */
@Component("tenantAccess")
public class TenantAccess {

    private final TenantMembershipRepository memberships;

    public TenantAccess(TenantMembershipRepository memberships) {
        this.memberships = memberships;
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
