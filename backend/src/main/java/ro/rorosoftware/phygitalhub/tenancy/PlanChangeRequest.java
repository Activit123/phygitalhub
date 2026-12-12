package ro.rorosoftware.phygitalhub.tenancy;

import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** O cerere de upgrade/downgrade. Fără {@code @TenantId}: o citește și echipa platformei, pentru toate firmele. */
@Entity
@Table(name = "plan_change_requests")
public class PlanChangeRequest {

    public enum Status { PENDING, APPROVED, REJECTED, CANCELLED }

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_plan", nullable = false, length = 20, updatable = false)
    private SubscriptionPlan currentPlan;

    @Enumerated(EnumType.STRING)
    @Column(name = "requested_plan", nullable = false, length = 20, updatable = false)
    private SubscriptionPlan requestedPlan;

    @Column(name = "requested_modules", nullable = false, length = 400, updatable = false)
    private String requestedModules;

    @Column(length = 500, updatable = false)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;

    @Column(name = "requested_by", updatable = false)
    private UUID requestedBy;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "decision_note", length = 500)
    private String decisionNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    protected PlanChangeRequest() {
    }

    public PlanChangeRequest(UUID tenantId, SubscriptionPlan currentPlan, SubscriptionPlan requestedPlan,
                             Set<PlatformModule> modules, String note, UUID requestedBy) {
        this.id = UUID.randomUUID();
        this.tenantId = tenantId;
        this.currentPlan = currentPlan;
        this.requestedPlan = requestedPlan;
        this.requestedModules = modules.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
        this.note = note;
        this.requestedBy = requestedBy;
        this.createdAt = Instant.now();
    }

    public void decide(Status status, UUID by, String note) {
        this.status = status;
        this.decidedBy = by;
        this.decisionNote = note;
        this.decidedAt = Instant.now();
    }

    public Set<PlatformModule> getRequestedModules() {
        if (requestedModules.isBlank()) {
            return EnumSet.noneOf(PlatformModule.class);
        }
        return Arrays.stream(requestedModules.split(",")).map(PlatformModule::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(PlatformModule.class)));
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public SubscriptionPlan getCurrentPlan() { return currentPlan; }
    public SubscriptionPlan getRequestedPlan() { return requestedPlan; }
    public String getNote() { return note; }
    public Status getStatus() { return status; }
    public UUID getRequestedBy() { return requestedBy; }
    public String getDecisionNote() { return decisionNote; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
}
