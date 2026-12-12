package ro.rorosoftware.phygitalhub.gamification;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.identity.TenantMembership;
import ro.rorosoftware.phygitalhub.loyalty.CoinLedger;
import ro.rorosoftware.phygitalhub.members.CurrentTenant;
import ro.rorosoftware.phygitalhub.members.MemberService;
import ro.rorosoftware.phygitalhub.tenancy.PlatformModule;

@Service
public class GamificationService {

    /** Clasamentul lunii se calculează pe ora României. */
    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");

    public record QuestView(UUID id, String title, String description, int target, int progress, boolean completed,
                            int xpReward, int coinReward, QuestCriterion criterion, QuestPeriod period, Integer minRon) {
    }

    public record AdvanceResult(QuestView quest, boolean justCompleted) {
    }

    public record LeaderboardEntry(int rank, UUID userId, String displayName, long xp, boolean me) {
    }

    public record Leaderboard(List<LeaderboardEntry> top, LeaderboardEntry me) {
    }

    private final QuestRepository quests;
    private final QuestProgressRepository progress;
    private final XpEventRepository xpEvents;
    private final XpLedger xp;
    private final CoinLedger coins;
    private final CurrentTenant currentTenant;
    private final MemberService members;

    public GamificationService(QuestRepository quests, QuestProgressRepository progress, XpEventRepository xpEvents,
                               XpLedger xp, CoinLedger coins, CurrentTenant currentTenant, MemberService members,
                               Clock clock) {
        this.clock = clock;
        this.quests = quests;
        this.progress = progress;
        this.xpEvents = xpEvents;
        this.xp = xp;
        this.coins = coins;
        this.currentTenant = currentTenant;
        this.members = members;
    }

    private final Clock clock;

    private String periodKey(Quest q) {
        return q.getPeriod().keyFor(LocalDate.now(clock.withZone(ZONE)));
    }

    /** Questurile active, cu progresul clientului în intervalul curent (săptămâna/luna asta pentru cele repetabile). */
    @Transactional(readOnly = true)
    public List<QuestView> questsFor(UUID userId) {
        Map<String, QuestProgress> mine = progress.findByUserId(userId).stream()
                .collect(Collectors.toMap(p -> p.getQuestId() + "/" + p.getPeriodKey(), Function.identity()));
        return quests.findByActiveTrueOrderByCreatedAtAsc().stream()
                .map(q -> view(q, mine.get(q.getId() + "/" + periodKey(q)))).toList();
    }

    private static QuestView view(Quest q, QuestProgress p) {
        return new QuestView(q.getId(), q.getTitle(), q.getDescription(), q.getTarget(),
                p == null ? 0 : p.getProgress(), p != null && p.getCompletedAt() != null,
                q.getXpReward(), q.getCoinReward(), q.getCriterion(), q.getPeriod(), q.getMinRon());
    }

    /** Personalul confirmă un pas dintr-un quest manual; la final clientul primește XP și (cu loialitate) monede. */
    @Transactional
    public AdvanceResult advance(TenantMembership member, UUID questId, UUID staffId) {
        Quest quest = quests.findById(questId).filter(Quest::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Questul nu există"));
        if (quest.getCriterion() != QuestCriterion.MANUAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Questul avansează automat, din bonuri");
        }
        QuestProgress p = progressFor(quest, member);
        if (p.getCompletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Questul e deja terminat");
        }
        boolean done = step(quest, p, member, 1, staffId);
        return new AdvanceResult(view(quest, p), done);
    }

    /**
     * Un bon înregistrat la casă avansează questurile automate. Întoarce questurile terminate exact acum
     * (premiile lor sunt deja acordate).
     */
    @Transactional
    public List<QuestView> onReceipt(TenantMembership member, int ron, UUID staffId) {
        List<QuestView> completed = new ArrayList<>();
        for (Quest quest : quests.findByActiveTrueOrderByCreatedAtAsc()) {
            int amount = quest.getCriterion().stepFor(ron, quest.getMinRon());
            if (amount <= 0) {
                continue;
            }
            QuestProgress p = progressFor(quest, member);
            if (step(quest, p, member, amount, staffId)) {
                completed.add(view(quest, p));
            }
        }
        return completed;
    }

    private QuestProgress progressFor(Quest quest, TenantMembership member) {
        String key = periodKey(quest);
        return progress.findByQuestIdAndUserIdAndPeriodKey(quest.getId(), member.getUserId(), key)
                .orElseGet(() -> new QuestProgress(quest.getId(), member.getUserId(), key));
    }

    private boolean step(Quest quest, QuestProgress p, TenantMembership member, int amount, UUID staffId) {
        boolean done = p.advance(amount, quest.getTarget());
        progress.save(p);
        if (done) {
            xp.award(member, quest.getXpReward(), "Quest: " + quest.getTitle());
            if (currentTenant.get().hasModule(PlatformModule.LOYALTY)) {
                coins.grant(member, quest.getCoinReward(), "Quest: " + quest.getTitle(), staffId);
            }
        }
        return done;
    }

    @Transactional(readOnly = true)
    public Leaderboard monthlyLeaderboard(UUID meId) {
        Instant since = ZonedDateTime.now(clock.withZone(ZONE)).withDayOfMonth(1).toLocalDate().atStartOfDay(ZONE).toInstant();
        List<XpEventRepository.UserXp> totals = xpEvents.totalsSince(since);
        Map<UUID, String> names = members.displayNames(totals.stream().map(XpEventRepository.UserXp::getUserId).toList());
        List<LeaderboardEntry> all = new ArrayList<>();
        for (int i = 0; i < totals.size(); i++) {
            var t = totals.get(i);
            all.add(new LeaderboardEntry(i + 1, t.getUserId(), names.getOrDefault(t.getUserId(), "?"), t.getTotal(),
                    t.getUserId().equals(meId)));
        }
        LeaderboardEntry me = all.stream().filter(LeaderboardEntry::me).findFirst().orElse(null);
        return new Leaderboard(all.stream().limit(10).toList(), me);
    }

    @Transactional(readOnly = true)
    public List<Quest> allQuests() {
        return quests.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public Quest createQuest(String title, String description, int target, int xpReward, int coinReward,
                             QuestCriterion criterion, QuestPeriod period, Integer minRon) {
        if (criterion != QuestCriterion.MANUAL && !currentTenant.get().hasModule(PlatformModule.LOYALTY)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Criteriile automate folosesc bonurile de la casă: activează modulul Loialitate");
        }
        if (criterion == QuestCriterion.RECEIPT_MIN_RON && (minRon == null || minRon < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Spune valoarea minimă a bonului");
        }
        return quests.save(new Quest(title, description, target, xpReward, coinReward, criterion, period, minRon));
    }

    @Transactional
    public Quest setQuestActive(UUID id, boolean active) {
        Quest q = quests.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        q.setActive(active);
        return quests.save(q);
    }
}
