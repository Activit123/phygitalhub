package ro.rorosoftware.phygitalhub.loyalty;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.gamification.GamificationService;
import ro.rorosoftware.phygitalhub.gamification.GamificationService.QuestView;
import ro.rorosoftware.phygitalhub.gamification.XpLedger;
import ro.rorosoftware.phygitalhub.identity.Codes;
import ro.rorosoftware.phygitalhub.identity.TenantMembership;
import ro.rorosoftware.phygitalhub.identity.TenantMembershipRepository;
import ro.rorosoftware.phygitalhub.tenancy.TenantContext;
import ro.rorosoftware.phygitalhub.members.CurrentTenant;
import ro.rorosoftware.phygitalhub.tenancy.PlatformModule;
import ro.rorosoftware.phygitalhub.tenancy.Tenant;

@Service
public class LoyaltyService {

    private final RewardRepository rewards;
    private final RewardRedemptionRepository redemptions;
    private final TenantMembershipRepository memberships;
    private final CoinLedger coins;
    private final XpLedger xp;
    private final CurrentTenant currentTenant;
    private final GamificationService gamification;

    public LoyaltyService(RewardRepository rewards, RewardRedemptionRepository redemptions,
                          TenantMembershipRepository memberships, CoinLedger coins, XpLedger xp,
                          CurrentTenant currentTenant, GamificationService gamification) {
        this.gamification = gamification;
        this.rewards = rewards;
        this.redemptions = redemptions;
        this.memberships = memberships;
        this.coins = coins;
        this.xp = xp;
        this.currentTenant = currentTenant;
    }

    public record ReceiptResult(int coinsAwarded, int xpAwarded, List<QuestView> completedQuests) {
    }

    /**
     * Bon la casă: monede după cursul firmei (lei × monede/leu). Dacă firma are și gamificare,
     * clientul primește și 1 XP pe leu.
     */
    @Transactional
    public ReceiptResult registerReceipt(TenantMembership member, int ron, UUID staffId) {
        Tenant tenant = currentTenant.get();
        int coinAmount = ron * tenant.getCoinsPerRon();
        coins.grant(member, coinAmount, "Bon de " + ron + " lei", staffId);
        boolean gamified = tenant.hasModule(PlatformModule.GAMIFICATION);
        int xpAmount = gamified ? ron : 0;
        xp.award(member, xpAmount, "Bon de " + ron + " lei");
        List<QuestView> completed = gamified ? gamification.onReceipt(member, ron, staffId) : List.of();
        return new ReceiptResult(coinAmount, xpAmount, completed);
    }

    @Transactional
    public void grantBonus(TenantMembership member, int amount, String reason, UUID staffId) {
        coins.grant(member, amount, reason, staffId);
    }

    /** Clientul cumpără un premiu: scade monedele atomic și primește un cod de folosit la casă. */
    @Transactional
    public RewardRedemption redeem(UUID userId, UUID rewardId) {
        Reward reward = rewards.findById(rewardId).filter(Reward::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Premiul nu există"));
        if (memberships.spendCoins(TenantContext.require(), userId, reward.getCost()) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nu ai destule monede");
        }
        coins.recordSpend(userId, reward.getCost(), "Premiu: " + reward.getName());
        return redemptions.save(new RewardRedemption(userId, reward.getId(), Codes.random(6), reward.getCost()));
    }

    @Transactional(readOnly = true)
    public RewardRedemption findRedemption(String code) {
        return redemptions.findByCode(Codes.normalize(code))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cod de premiu inexistent"));
    }

    @Transactional
    public RewardRedemption useRedemption(String code, UUID staffId) {
        RewardRedemption r = findRedemption(code);
        if (r.getStatus() != RewardRedemption.Status.ISSUED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Codul a fost deja folosit");
        }
        r.markUsed(staffId);
        return redemptions.save(r);
    }

    @Transactional(readOnly = true)
    public Reward reward(UUID id) {
        return rewards.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<Reward> activeRewards() {
        return rewards.findByActiveTrueOrderByCostAsc();
    }

    @Transactional(readOnly = true)
    public List<Reward> allRewards() {
        return rewards.findAllByOrderByCostAsc();
    }

    @Transactional
    public Reward createReward(String name, String description, int cost) {
        return rewards.save(new Reward(name, description, cost));
    }

    @Transactional
    public Reward setRewardActive(UUID id, boolean active) {
        Reward r = reward(id);
        r.setActive(active);
        return rewards.save(r);
    }

    @Transactional(readOnly = true)
    public List<RewardRedemption> myRedemptions(UUID userId) {
        return redemptions.findTop20ByUserIdOrderByCreatedAtDesc(userId);
    }
}
