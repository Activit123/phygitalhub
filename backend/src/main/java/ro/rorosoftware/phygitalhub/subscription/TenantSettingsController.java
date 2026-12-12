package ro.rorosoftware.phygitalhub.subscription;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ro.rorosoftware.phygitalhub.identity.CurrentUser;
import ro.rorosoftware.phygitalhub.identity.MembershipRole;
import ro.rorosoftware.phygitalhub.members.StaffService;
import ro.rorosoftware.phygitalhub.members.StaffService.StaffView;
import ro.rorosoftware.phygitalhub.members.StatsService;
import ro.rorosoftware.phygitalhub.tenancy.PlatformModule;
import ro.rorosoftware.phygitalhub.tenancy.SubscriptionPlan;

/** Dashboard-ul firmei: cifre, aspect, module, abonament, echipă. */
@RestController
public class TenantSettingsController {

    private static final String OWNER = "@tenantAccess.hasRole('OWNER')";
    private static final String COLOR = "^#[0-9a-fA-F]{6}$";

    public record AppearanceRequest(@Size(max = 100) String appName, @Size(max = 500) String logoUrl,
                                    @NotNull @Pattern(regexp = COLOR) String primaryColor,
                                    @NotNull @Pattern(regexp = COLOR) String secondaryColor,
                                    @Min(1) @Max(100) Integer coinsPerRon) {
    }

    public record ModulesRequest(@NotNull Set<PlatformModule> modules) {
    }

    public record PlanRequest(@NotNull SubscriptionPlan plan, Set<PlatformModule> modules, @Size(max = 500) String note) {
    }

    public record StaffRequest(@NotBlank @Email @Size(max = 254) String email, @Size(max = 100) String password,
                               @Size(max = 100) String displayName, MembershipRole role) {
    }

    private final TenantSettingsService settings;
    private final StaffService staff;
    private final StatsService stats;

    public TenantSettingsController(TenantSettingsService settings, StaffService staff, StatsService stats) {
        this.settings = settings;
        this.staff = staff;
        this.stats = stats;
    }

    @GetMapping("/api/plans")
    public List<PlanInfo> plans() {
        return PlanInfo.all();
    }

    @GetMapping("/api/tenant/stats")
    @PreAuthorize("@tenantAccess.hasRole('OWNER','STAFF')")
    public StatsService.Stats stats() {
        return stats.stats();
    }

    @GetMapping("/api/tenant/settings")
    @PreAuthorize(OWNER)
    public TenantSettingsService.Settings settings() {
        return settings.settings();
    }

    @PatchMapping("/api/tenant/appearance")
    @PreAuthorize(OWNER)
    public TenantSettingsService.Settings appearance(@Valid @RequestBody AppearanceRequest r) {
        return settings.updateAppearance(r.appName(), r.logoUrl(), r.primaryColor(), r.secondaryColor(), r.coinsPerRon());
    }

    @PutMapping("/api/tenant/modules")
    @PreAuthorize(OWNER)
    public TenantSettingsService.Settings modules(@Valid @RequestBody ModulesRequest r) {
        return settings.setModules(r.modules());
    }

    @GetMapping("/api/tenant/plan-requests")
    @PreAuthorize(OWNER)
    public List<PlanRequestView> planRequests() {
        return settings.myRequests();
    }

    @PostMapping("/api/tenant/plan-requests")
    @PreAuthorize(OWNER)
    @ResponseStatus(HttpStatus.CREATED)
    public PlanRequestView requestPlan(@Valid @RequestBody PlanRequest r) {
        return settings.requestPlan(r.plan(), r.modules(), r.note(), CurrentUser.id().orElseThrow());
    }

    @PostMapping("/api/tenant/plan-requests/{id}/cancel")
    @PreAuthorize(OWNER)
    public PlanRequestView cancel(@PathVariable UUID id) {
        return settings.cancelRequest(id, CurrentUser.id().orElseThrow());
    }

    @GetMapping("/api/tenant/staff")
    @PreAuthorize(OWNER)
    public List<StaffView> staff() {
        return staff.list();
    }

    @PostMapping("/api/tenant/staff")
    @PreAuthorize(OWNER)
    @ResponseStatus(HttpStatus.CREATED)
    public StaffView addStaff(@Valid @RequestBody StaffRequest r) {
        return staff.add(r.email(), r.password(), r.displayName(), r.role() == null ? MembershipRole.STAFF : r.role());
    }

    @DeleteMapping("/api/tenant/staff/{userId}")
    @PreAuthorize(OWNER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeStaff(@PathVariable UUID userId) {
        staff.remove(userId);
    }
}
