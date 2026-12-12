package ro.rorosoftware.phygitalhub.subscription;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Size;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ro.rorosoftware.phygitalhub.identity.CurrentUser;

/** Cererile de abonament, văzute de echipa platformei (doar admini, vezi SecurityConfig). */
@RestController
public class PlatformPlanRequestController {

    public record DecisionRequest(@Size(max = 500) String note) {
    }

    private final PlatformAdminService admin;

    public PlatformPlanRequestController(PlatformAdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/api/platform/plan-requests")
    public List<PlanRequestView> list(@RequestParam(defaultValue = "true") boolean pending) {
        return admin.requests(pending);
    }

    @PostMapping("/api/platform/plan-requests/{id}/approve")
    public PlanRequestView approve(@PathVariable UUID id, @RequestBody(required = false) DecisionRequest r) {
        return admin.approve(id, CurrentUser.id().orElseThrow(), r == null ? null : r.note());
    }

    @PostMapping("/api/platform/plan-requests/{id}/reject")
    public PlanRequestView reject(@PathVariable UUID id, @RequestBody(required = false) DecisionRequest r) {
        return admin.reject(id, CurrentUser.id().orElseThrow(), r == null ? null : r.note());
    }
}
