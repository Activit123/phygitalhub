package ro.rorosoftware.phygitalhub.tenancy;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.identity.IdentityService;
import ro.rorosoftware.phygitalhub.identity.MembershipRole;
import ro.rorosoftware.phygitalhub.identity.User;
import ro.rorosoftware.phygitalhub.identity.UserRepository;
import ro.rorosoftware.phygitalhub.tenancy.TenantDtos.CreateTenantRequest;
import ro.rorosoftware.phygitalhub.tenancy.TenantDtos.OwnerRequest;

/**
 * Crearea unei firme noi împreună cu administratorul ei. Nu e o singură tranzacție (membrul trebuie salvat
 * în contextul noii firme), așa că datele administratorului se validează înainte de a crea firma.
 */
@Service
public class TenantOnboarding {

    private final TenantService tenants;
    private final IdentityService identity;
    private final UserRepository users;

    public TenantOnboarding(TenantService tenants, IdentityService identity, UserRepository users) {
        this.tenants = tenants;
        this.identity = identity;
        this.users = users;
    }

    public Tenant createWithOwner(CreateTenantRequest request) {
        OwnerRequest owner = request.owner();
        User existing = owner == null ? null : users.findByEmail(User.normalizeEmail(owner.email())).orElse(null);
        if (owner != null && existing == null && (owner.password() == null || owner.password().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parola administratorului e obligatorie pentru un cont nou");
        }
        Tenant tenant = tenants.create(request);
        if (owner != null) {
            User user = existing != null ? existing
                    : identity.createUser(owner.email(), owner.password(), owner.displayName(), false);
            identity.addMember(tenant.getId(), user.getId(), MembershipRole.OWNER);
        }
        return tenant;
    }
}
