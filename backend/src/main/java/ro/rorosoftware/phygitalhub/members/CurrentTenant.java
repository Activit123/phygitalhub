package ro.rorosoftware.phygitalhub.members;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.tenancy.Tenant;
import ro.rorosoftware.phygitalhub.tenancy.TenantContext;
import ro.rorosoftware.phygitalhub.tenancy.TenantRepository;

/** Firma cererii curente, ca entitate (setări, module). */
@Component
public class CurrentTenant {

    private final TenantRepository tenants;

    public CurrentTenant(TenantRepository tenants) {
        this.tenants = tenants;
    }

    public Tenant get() {
        return tenants.findById(TenantContext.require())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
