package ro.rorosoftware.phygitalhub.subscription;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.identity.MembershipRole;
import ro.rorosoftware.phygitalhub.identity.TenantMembershipRepository;
import ro.rorosoftware.phygitalhub.identity.UserRepository;
import ro.rorosoftware.phygitalhub.location.LocationRepository;
import ro.rorosoftware.phygitalhub.tenancy.PlanChangeRequest;
import ro.rorosoftware.phygitalhub.tenancy.PlanChangeRequestRepository;
import ro.rorosoftware.phygitalhub.tenancy.PlatformModule;
import ro.rorosoftware.phygitalhub.tenancy.SubscriptionPlan;
import ro.rorosoftware.phygitalhub.tenancy.Tenant;
import ro.rorosoftware.phygitalhub.tenancy.TenantBranding;
import ro.rorosoftware.phygitalhub.tenancy.TenantContext;
import ro.rorosoftware.phygitalhub.tenancy.TenantRepository;
import ro.rorosoftware.phygitalhub.tenancy.TenantStatus;

/** Setările pe care patronul firmei le schimbă singur: aspect, module din plan, cereri de abonament. */
@Service
public class TenantSettingsService {

    public record Usage(long locations, Integer maxLocations, long staff, Integer maxStaff) {
    }

    public record Settings(String slug, String name, TenantStatus status, PlanInfo plan, String appName, String logoUrl,
                           String primaryColor, String secondaryColor, int coinsPerRon, Set<PlatformModule> modules,
                           Usage usage, PlanRequestView pendingRequest) {
    }

    private final TenantRepository tenants;
    private final PlanChangeRequestRepository requests;
    private final LocationRepository locations;
    private final TenantMembershipRepository memberships;
    private final UserRepository users;

    public TenantSettingsService(TenantRepository tenants, PlanChangeRequestRepository requests,
                                 LocationRepository locations, TenantMembershipRepository memberships,
                                 UserRepository users) {
        this.tenants = tenants;
        this.requests = requests;
        this.locations = locations;
        this.memberships = memberships;
        this.users = users;
    }

    private Tenant current() {
        return tenants.findById(TenantContext.require()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Settings settings() {
        Tenant t = current();
        TenantBranding b = t.getBranding();
        SubscriptionPlan p = t.getPlan();
        Usage usage = new Usage(locations.count(), p.maxLocations(), memberships.countByRole(MembershipRole.STAFF), p.maxStaff());
        PlanRequestView pending = requests.findFirstByTenantIdAndStatus(t.getId(), PlanChangeRequest.Status.PENDING)
                .map(r -> view(r, t)).orElse(null);
        return new Settings(t.getSlug(), t.getName(), t.getStatus(), PlanInfo.of(p),
                b == null ? null : b.getAppName(), b == null ? null : b.getLogoUrl(),
                b == null ? null : b.getPrimaryColor(), b == null ? null : b.getSecondaryColor(),
                t.getCoinsPerRon(), t.getModules(), usage, pending);
    }

    @Transactional
    public Settings updateAppearance(String appName, String logoUrl, String primaryColor, String secondaryColor,
                                     Integer coinsPerRon) {
        Tenant t = current();
        t.setBranding(new TenantBranding(blankToNull(appName), blankToNull(logoUrl), primaryColor, secondaryColor));
        if (coinsPerRon != null) {
            t.setCoinsPerRon(coinsPerRon);
        }
        tenants.save(t);
        return settings();
    }

    /**
     * Firma își alege modulele active. Poate porni doar module incluse în plan (sau acordate deja de echipa
     * platformei) și poate opri orice modul.
     */
    @Transactional
    public Settings setModules(Set<PlatformModule> wanted) {
        Tenant t = current();
        for (PlatformModule m : wanted) {
            if (!t.getPlan().includes(m) && !t.hasModule(m)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Modulul nu e inclus în planul " + t.getPlan().label() + ": cere un upgrade");
            }
        }
        t.setModules(wanted);
        tenants.save(t);
        return settings();
    }

    @Transactional
    public PlanRequestView requestPlan(SubscriptionPlan plan, Set<PlatformModule> modules, String note, UUID userId) {
        Tenant t = current();
        if (requests.findFirstByTenantIdAndStatus(t.getId(), PlanChangeRequest.Status.PENDING).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ai deja o cerere în așteptare");
        }
        Set<PlatformModule> wanted = modules == null || modules.isEmpty() ? plan.modules() : EnumSet.copyOf(modules);
        if (plan == t.getPlan() && wanted.equals(t.getModules())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ai deja acest plan și aceste module");
        }
        for (PlatformModule m : wanted) {
            if (!plan.includes(m)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Modulul nu e inclus în planul " + plan.label());
            }
        }
        PlanChangeRequest r = requests.save(new PlanChangeRequest(t.getId(), t.getPlan(), plan, wanted,
                blankToNull(note), userId));
        return view(r, t);
    }

    @Transactional
    public PlanRequestView cancelRequest(UUID id, UUID userId) {
        Tenant t = current();
        PlanChangeRequest r = requests.findById(id).filter(x -> x.getTenantId().equals(t.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (r.getStatus() != PlanChangeRequest.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cererea nu mai e în așteptare");
        }
        r.decide(PlanChangeRequest.Status.CANCELLED, userId, null);
        return view(requests.save(r), t);
    }

    @Transactional(readOnly = true)
    public List<PlanRequestView> myRequests() {
        Tenant t = current();
        return requests.findTop20ByTenantIdOrderByCreatedAtDesc(t.getId()).stream().map(r -> view(r, t)).toList();
    }

    /** Limita de locații a planului (null = nelimitat). */
    @Transactional(readOnly = true)
    public void checkLocationLimit() {
        Integer max = current().getPlan().maxLocations();
        if (max != null && locations.count() >= max) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Planul tău permite " + max + (max == 1 ? " locație" : " locații") + ": cere un upgrade");
        }
    }

    @Transactional(readOnly = true)
    public void checkStaffLimit() {
        Integer max = current().getPlan().maxStaff();
        if (max != null && memberships.countByRole(MembershipRole.STAFF) >= max) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Planul tău permite " + max + " conturi de personal: cere un upgrade");
        }
    }

    private PlanRequestView view(PlanChangeRequest r, Tenant t) {
        String by = r.getRequestedBy() == null ? null : users.findById(r.getRequestedBy()).map(u -> u.getEmail()).orElse(null);
        return PlanRequestView.of(r, t.getName(), t.getSlug(), by);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
