package ro.rorosoftware.phygitalhub.subscription;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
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
import ro.rorosoftware.phygitalhub.tenancy.TenantContext;
import ro.rorosoftware.phygitalhub.tenancy.TenantRepository;
import ro.rorosoftware.phygitalhub.tenancy.TenantStatus;

/** Hub-ul echipei PhygitalHub: firme, cifre pe firmă, cereri de abonament. */
@Service
public class PlatformAdminService {

    public record TenantOverview(UUID id, String slug, String name, TenantStatus status, SubscriptionPlan plan,
                                 Set<PlatformModule> modules, long customers, long staff, long locations,
                                 String primaryColor, boolean pendingRequest, java.time.Instant createdAt) {
    }

    private final TenantRepository tenants;
    private final PlanChangeRequestRepository requests;
    private final TenantMembershipRepository memberships;
    private final LocationRepository locations;
    private final UserRepository users;
    private final TransactionTemplate tenantTx;

    public PlatformAdminService(TenantRepository tenants, PlanChangeRequestRepository requests,
                                TenantMembershipRepository memberships, LocationRepository locations,
                                UserRepository users, PlatformTransactionManager txManager) {
        this.tenants = tenants;
        this.requests = requests;
        this.memberships = memberships;
        this.locations = locations;
        this.users = users;
        this.tenantTx = new TransactionTemplate(txManager);
        this.tenantTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.tenantTx.setReadOnly(true);
    }

    /** Datele unei firme sunt izolate (RLS), așa că le citim intrând pe rând în contextul fiecărei firme. */
    private <T> T inTenant(UUID tenantId, Supplier<T> work) {
        TenantContext.set(tenantId);
        try {
            return tenantTx.execute(status -> work.get());
        } finally {
            TenantContext.clear();
        }
    }

    public List<TenantOverview> overview() {
        List<Tenant> all = tenants.findAll();
        Set<UUID> pending = requests.findByStatusOrderByCreatedAtAsc(PlanChangeRequest.Status.PENDING).stream()
                .map(PlanChangeRequest::getTenantId).collect(Collectors.toSet());
        return all.stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(t -> {
                    long[] counts = inTenant(t.getId(), () -> new long[] {
                            memberships.countByRole(MembershipRole.CUSTOMER),
                            memberships.countByRole(MembershipRole.STAFF),
                            locations.count() });
                    return new TenantOverview(t.getId(), t.getSlug(), t.getName(), t.getStatus(), t.getPlan(),
                            t.getModules(), counts[0], counts[1], counts[2],
                            t.getBranding() == null ? null : t.getBranding().getPrimaryColor(),
                            pending.contains(t.getId()), t.getCreatedAt());
                }).toList();
    }

    /** Echipa platformei poate schimba orice: plan, status, module (inclusiv module în afara planului). */
    @Transactional
    public Tenant update(UUID id, String name, SubscriptionPlan plan, TenantStatus status, Set<PlatformModule> modules) {
        Tenant t = tenants.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (name != null && !name.isBlank()) {
            t.setName(name.trim());
        }
        if (plan != null) {
            t.setPlan(plan);
        }
        if (status != null) {
            t.setStatus(status);
        }
        if (modules != null) {
            t.setModules(modules);
        }
        return tenants.save(t);
    }

    @Transactional(readOnly = true)
    public List<PlanRequestView> requests(boolean onlyPending) {
        List<PlanChangeRequest> list = onlyPending
                ? requests.findByStatusOrderByCreatedAtAsc(PlanChangeRequest.Status.PENDING)
                : requests.findTop100ByOrderByCreatedAtDesc();
        Map<UUID, Tenant> byId = tenants.findAllById(list.stream().map(PlanChangeRequest::getTenantId).toList())
                .stream().collect(Collectors.toMap(Tenant::getId, Function.identity()));
        return list.stream().map(r -> view(r, byId.get(r.getTenantId()))).toList();
    }

    /** Aprobarea schimbă planul și pune modulele cerute; aplicația clienților le preia imediat. */
    @Transactional
    public PlanRequestView approve(UUID id, UUID adminId, String note) {
        PlanChangeRequest r = pending(id);
        Tenant t = tenants.findById(r.getTenantId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        t.setPlan(r.getRequestedPlan());
        Set<PlatformModule> modules = EnumSet.noneOf(PlatformModule.class);
        modules.addAll(r.getRequestedModules());
        t.setModules(modules);
        tenants.save(t);
        r.decide(PlanChangeRequest.Status.APPROVED, adminId, note);
        return view(requests.save(r), t);
    }

    @Transactional
    public PlanRequestView reject(UUID id, UUID adminId, String note) {
        PlanChangeRequest r = pending(id);
        r.decide(PlanChangeRequest.Status.REJECTED, adminId, note);
        return view(requests.save(r), tenants.findById(r.getTenantId()).orElse(null));
    }

    private PlanChangeRequest pending(UUID id) {
        PlanChangeRequest r = requests.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (r.getStatus() != PlanChangeRequest.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cererea a fost deja procesată");
        }
        return r;
    }

    private PlanRequestView view(PlanChangeRequest r, Tenant t) {
        String by = r.getRequestedBy() == null ? null : users.findById(r.getRequestedBy()).map(u -> u.getEmail()).orElse(null);
        return PlanRequestView.of(r, t == null ? "?" : t.getName(), t == null ? null : t.getSlug(), by);
    }
}
