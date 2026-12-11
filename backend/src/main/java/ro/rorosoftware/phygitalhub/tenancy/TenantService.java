package ro.rorosoftware.phygitalhub.tenancy;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.tenancy.TenantDtos.BrandingRequest;
import ro.rorosoftware.phygitalhub.tenancy.TenantDtos.CreateTenantRequest;

@Service
public class TenantService {

    private final TenantRepository tenants;

    public TenantService(TenantRepository tenants) {
        this.tenants = tenants;
    }

    @Transactional
    public Tenant create(CreateTenantRequest request) {
        if (tenants.existsBySlug(request.slug())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slug-ul este deja folosit");
        }
        BrandingRequest b = request.branding();
        TenantBranding branding = b == null
                ? new TenantBranding(request.name(), null, null, null)
                : new TenantBranding(b.appName() != null ? b.appName() : request.name(),
                        b.logoUrl(), b.primaryColor(), b.secondaryColor());
        return tenants.save(new Tenant(request.slug(), request.name(), request.plan(), branding, request.modules()));
    }

    @Transactional(readOnly = true)
    public List<Tenant> findAll() {
        return tenants.findAll();
    }

    @Transactional(readOnly = true)
    public Tenant current() {
        return tenants.findById(TenantContext.require())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
