package ro.rorosoftware.phygitalhub.members;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ro.rorosoftware.phygitalhub.gamification.QuestProgressRepository;
import ro.rorosoftware.phygitalhub.gamification.QuestRepository;
import ro.rorosoftware.phygitalhub.identity.MembershipRole;
import ro.rorosoftware.phygitalhub.identity.TenantMembershipRepository;
import ro.rorosoftware.phygitalhub.loyalty.CoinTransaction;
import ro.rorosoftware.phygitalhub.loyalty.CoinTransactionRepository;
import ro.rorosoftware.phygitalhub.loyalty.RewardRedemptionRepository;

/** Cifrele de pe prima pagină a dashboard-ului firmei (luna curentă, ora României). */
@Service
public class StatsService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");

    public record Day(LocalDate date, long visits, long ron) {
    }

    public record Stats(long customers, long newCustomersThisMonth, long visitsThisMonth, long ronThisMonth,
                        long coinsIssuedThisMonth, long rewardsRedeemedThisMonth, long questsCompletedThisMonth,
                        long activeQuests, List<Day> last14Days) {
    }

    private final TenantMembershipRepository memberships;
    private final CoinTransactionRepository coins;
    private final RewardRedemptionRepository redemptions;
    private final QuestProgressRepository progress;
    private final QuestRepository quests;
    private final Clock clock;

    public StatsService(TenantMembershipRepository memberships, CoinTransactionRepository coins,
                        RewardRedemptionRepository redemptions, QuestProgressRepository progress,
                        QuestRepository quests, Clock clock) {
        this.memberships = memberships;
        this.coins = coins;
        this.redemptions = redemptions;
        this.progress = progress;
        this.quests = quests;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Stats stats() {
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        Instant monthStart = today.withDayOfMonth(1).atStartOfDay(ZONE).toInstant();
        LocalDate firstDay = today.minusDays(13);
        Instant since = (firstDay.isBefore(today.withDayOfMonth(1)) ? firstDay : today.withDayOfMonth(1))
                .atStartOfDay(ZONE).toInstant();

        List<CoinTransaction> receipts = coins.findByReasonStartingWithAndCreatedAtGreaterThanEqual("Bon de ", since);
        Map<LocalDate, List<CoinTransaction>> byDay = receipts.stream()
                .collect(Collectors.groupingBy(t -> t.getCreatedAt().atZone(ZONE).toLocalDate()));
        List<Day> days = new ArrayList<>();
        for (LocalDate d = firstDay; !d.isAfter(today); d = d.plusDays(1)) {
            List<CoinTransaction> list = byDay.getOrDefault(d, List.of());
            days.add(new Day(d, list.size(), list.stream().mapToLong(StatsService::ron).sum()));
        }
        List<CoinTransaction> month = receipts.stream().filter(t -> !t.getCreatedAt().isBefore(monthStart)).toList();

        return new Stats(
                memberships.countByRole(MembershipRole.CUSTOMER),
                memberships.countByRoleAndCreatedAtGreaterThanEqual(MembershipRole.CUSTOMER, monthStart),
                month.size(),
                month.stream().mapToLong(StatsService::ron).sum(),
                coins.coinsIssuedSince(monthStart),
                redemptions.countByCreatedAtGreaterThanEqual(monthStart),
                progress.countByCompletedAtGreaterThanEqual(monthStart),
                quests.countByActiveTrue(),
                days);
    }

    /** „Bon de 45 lei” → 45 */
    private static long ron(CoinTransaction t) {
        try {
            return Long.parseLong(t.getReason().replaceAll("[^0-9]", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
