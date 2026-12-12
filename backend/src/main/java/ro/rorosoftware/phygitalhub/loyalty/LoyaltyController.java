package ro.rorosoftware.phygitalhub.loyalty;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ro.rorosoftware.phygitalhub.identity.CurrentUser;
import ro.rorosoftware.phygitalhub.gamification.GamificationService.QuestView;
import ro.rorosoftware.phygitalhub.members.MemberService;
import ro.rorosoftware.phygitalhub.members.MemberService.MemberProfile;

/** Modulul LOIALITATE: monede, premii, coduri. Totul e blocat dacă firma nu are modulul. */
@RestController
public class LoyaltyController {

    private static final String MEMBER = "@tenantAccess.isMember() and @tenantAccess.moduleEnabled('LOYALTY')";
    private static final String STAFF = "@tenantAccess.hasRole('OWNER','STAFF') and @tenantAccess.moduleEnabled('LOYALTY')";
    private static final String OWNER = "@tenantAccess.hasRole('OWNER') and @tenantAccess.moduleEnabled('LOYALTY')";

    public record RewardView(UUID id, String name, String description, int cost, boolean active) {
        static RewardView from(Reward r) {
            return new RewardView(r.getId(), r.getName(), r.getDescription(), r.getCost(), r.isActive());
        }
    }

    public record RedemptionView(UUID id, String code, String rewardName, int cost, RewardRedemption.Status status,
                                 Instant createdAt, Instant usedAt) {
    }

    public record CreateRewardRequest(@NotBlank @Size(max = 120) String name, @Size(max = 500) String description,
                                      @NotNull @Min(1) @Max(1_000_000) Integer cost) {
    }

    public record ActiveRequest(@NotNull Boolean active) {
    }

    public record ReceiptRequest(@NotNull @Min(1) @Max(100_000) Integer ron) {
    }

    public record BonusRequest(@NotNull @Min(1) @Max(100_000) Integer coins, @NotBlank @Size(max = 200) String reason) {
    }

    public record ReceiptResponse(int coinsAwarded, int xpAwarded, List<QuestView> completedQuests, MemberProfile member) {
    }

    public record UseRedemptionResponse(RedemptionView redemption, String customer) {
    }

    private final LoyaltyService loyalty;
    private final MemberService members;

    public LoyaltyController(LoyaltyService loyalty, MemberService members) {
        this.loyalty = loyalty;
        this.members = members;
    }

    private RedemptionView view(RewardRedemption r) {
        return new RedemptionView(r.getId(), r.getCode(), loyalty.reward(r.getRewardId()).getName(), r.getCost(),
                r.getStatus(), r.getCreatedAt(), r.getUsedAt());
    }

    // ---- client ----

    @GetMapping("/api/loyalty/rewards")
    @PreAuthorize(MEMBER)
    public List<RewardView> rewards() {
        return loyalty.activeRewards().stream().map(RewardView::from).toList();
    }

    @PostMapping("/api/loyalty/rewards/{id}/redeem")
    @PreAuthorize(MEMBER)
    @ResponseStatus(HttpStatus.CREATED)
    public RedemptionView redeem(@PathVariable UUID id) {
        UUID userId = members.currentMembership().getUserId();
        return view(loyalty.redeem(userId, id));
    }

    @GetMapping("/api/loyalty/my/redemptions")
    @PreAuthorize(MEMBER)
    public List<RedemptionView> myRedemptions() {
        UUID userId = members.currentMembership().getUserId();
        return loyalty.myRedemptions(userId).stream().map(this::view).toList();
    }

    // ---- administratorul firmei ----

    @GetMapping("/api/loyalty/admin/rewards")
    @PreAuthorize(OWNER)
    public List<RewardView> allRewards() {
        return loyalty.allRewards().stream().map(RewardView::from).toList();
    }

    @PostMapping("/api/loyalty/admin/rewards")
    @PreAuthorize(OWNER)
    @ResponseStatus(HttpStatus.CREATED)
    public RewardView createReward(@Valid @RequestBody CreateRewardRequest request) {
        return RewardView.from(loyalty.createReward(request.name().trim(), request.description(), request.cost()));
    }

    @PatchMapping("/api/loyalty/admin/rewards/{id}")
    @PreAuthorize(OWNER)
    public RewardView setActive(@PathVariable UUID id, @Valid @RequestBody ActiveRequest request) {
        return RewardView.from(loyalty.setRewardActive(id, request.active()));
    }

    // ---- casa (personal) ----

    @PostMapping("/api/staff/members/{code}/receipt")
    @PreAuthorize(STAFF)
    public ReceiptResponse receipt(@PathVariable String code, @Valid @RequestBody ReceiptRequest request) {
        var member = members.byCode(code);
        var result = loyalty.registerReceipt(member, request.ron(), CurrentUser.id().orElseThrow());
        return new ReceiptResponse(result.coinsAwarded(), result.xpAwarded(), result.completedQuests(), members.profile(members.byCode(code)));
    }

    @PostMapping("/api/staff/members/{code}/bonus")
    @PreAuthorize(STAFF)
    public MemberProfile bonus(@PathVariable String code, @Valid @RequestBody BonusRequest request) {
        var member = members.byCode(code);
        loyalty.grantBonus(member, request.coins(), request.reason().trim(), CurrentUser.id().orElseThrow());
        return members.profile(members.byCode(code));
    }

    @GetMapping("/api/staff/redemptions/{code}")
    @PreAuthorize(STAFF)
    public UseRedemptionResponse redemption(@PathVariable String code) {
        RewardRedemption r = loyalty.findRedemption(code);
        return new UseRedemptionResponse(view(r), customerName(r));
    }

    @PostMapping("/api/staff/redemptions/{code}/use")
    @PreAuthorize(STAFF)
    public UseRedemptionResponse useRedemption(@PathVariable String code) {
        RewardRedemption r = loyalty.useRedemption(code, CurrentUser.id().orElseThrow());
        return new UseRedemptionResponse(view(r), customerName(r));
    }

    private String customerName(RewardRedemption r) {
        return members.displayNames(List.of(r.getUserId())).getOrDefault(r.getUserId(), "?");
    }
}
