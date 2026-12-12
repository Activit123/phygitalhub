package ro.rorosoftware.phygitalhub.subscription;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import ro.rorosoftware.phygitalhub.tenancy.PlanChangeRequest;
import ro.rorosoftware.phygitalhub.tenancy.PlatformModule;
import ro.rorosoftware.phygitalhub.tenancy.SubscriptionPlan;

public record PlanRequestView(UUID id, UUID tenantId, String tenantName, String tenantSlug, SubscriptionPlan currentPlan,
                              SubscriptionPlan requestedPlan, Set<PlatformModule> requestedModules, String note,
                              PlanChangeRequest.Status status, String requestedBy, String decisionNote,
                              Instant createdAt, Instant decidedAt) {

    public static PlanRequestView of(PlanChangeRequest r, String tenantName, String tenantSlug, String requestedBy) {
        return new PlanRequestView(r.getId(), r.getTenantId(), tenantName, tenantSlug, r.getCurrentPlan(),
                r.getRequestedPlan(), r.getRequestedModules(), r.getNote(), r.getStatus(), requestedBy,
                r.getDecisionNote(), r.getCreatedAt(), r.getDecidedAt());
    }
}
