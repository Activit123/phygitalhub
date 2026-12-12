package ro.rorosoftware.phygitalhub.gamification;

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

import ro.rorosoftware.phygitalhub.gamification.GamificationService.AdvanceResult;
import ro.rorosoftware.phygitalhub.gamification.GamificationService.Leaderboard;
import ro.rorosoftware.phygitalhub.gamification.GamificationService.QuestView;
import ro.rorosoftware.phygitalhub.identity.CurrentUser;
import ro.rorosoftware.phygitalhub.members.MemberService;

/** Modulul GAMIFICARE: XP, niveluri, quest-uri, clasament. Blocat dacă firma nu are modulul. */
@RestController
public class GamificationController {

    private static final String MEMBER = "@tenantAccess.isMember() and @tenantAccess.moduleEnabled('GAMIFICATION')";
    private static final String STAFF = "@tenantAccess.hasRole('OWNER','STAFF') and @tenantAccess.moduleEnabled('GAMIFICATION')";
    private static final String OWNER = "@tenantAccess.hasRole('OWNER') and @tenantAccess.moduleEnabled('GAMIFICATION')";

    public record QuestAdminView(UUID id, String title, String description, int target, int xpReward, int coinReward,
                                 QuestCriterion criterion, QuestPeriod period, Integer minRon, boolean active) {
        static QuestAdminView from(Quest q) {
            return new QuestAdminView(q.getId(), q.getTitle(), q.getDescription(), q.getTarget(), q.getXpReward(),
                    q.getCoinReward(), q.getCriterion(), q.getPeriod(), q.getMinRon(), q.isActive());
        }
    }

    /** target: număr de pași (MANUAL, VISITS, RECEIPT_MIN_RON) sau lei de cheltuit (SPEND_RON). */
    public record CreateQuestRequest(@NotBlank @Size(max = 120) String title, @Size(max = 500) String description,
                                     @NotNull @Min(1) @Max(1_000_000) Integer target,
                                     @NotNull @Min(0) @Max(100_000) Integer xpReward,
                                     @NotNull @Min(0) @Max(100_000) Integer coinReward,
                                     QuestCriterion criterion, QuestPeriod period,
                                     @Min(1) @Max(100_000) Integer minRon) {
    }

    public record ActiveRequest(@NotNull Boolean active) {
    }

    private final GamificationService gamification;
    private final MemberService members;

    public GamificationController(GamificationService gamification, MemberService members) {
        this.gamification = gamification;
        this.members = members;
    }

    @GetMapping("/api/gamification/quests")
    @PreAuthorize(MEMBER)
    public List<QuestView> myQuests() {
        return gamification.questsFor(members.currentMembership().getUserId());
    }

    @GetMapping("/api/gamification/leaderboard")
    @PreAuthorize(MEMBER)
    public Leaderboard leaderboard() {
        return gamification.monthlyLeaderboard(CurrentUser.id().orElseThrow());
    }

    @GetMapping("/api/gamification/admin/quests")
    @PreAuthorize(OWNER)
    public List<QuestAdminView> allQuests() {
        return gamification.allQuests().stream().map(QuestAdminView::from).toList();
    }

    @PostMapping("/api/gamification/admin/quests")
    @PreAuthorize(OWNER)
    @ResponseStatus(HttpStatus.CREATED)
    public QuestAdminView create(@Valid @RequestBody CreateQuestRequest r) {
        return QuestAdminView.from(gamification.createQuest(r.title().trim(), r.description(), r.target(),
                r.xpReward(), r.coinReward(),
                r.criterion() == null ? QuestCriterion.MANUAL : r.criterion(),
                r.period() == null ? QuestPeriod.ONCE : r.period(), r.minRon()));
    }

    @PatchMapping("/api/gamification/admin/quests/{id}")
    @PreAuthorize(OWNER)
    public QuestAdminView setActive(@PathVariable UUID id, @Valid @RequestBody ActiveRequest r) {
        return QuestAdminView.from(gamification.setQuestActive(id, r.active()));
    }

    @PostMapping("/api/staff/members/{code}/quests/{questId}/progress")
    @PreAuthorize(STAFF)
    public AdvanceResult advance(@PathVariable String code, @PathVariable UUID questId) {
        return gamification.advance(members.byCode(code), questId, CurrentUser.id().orElseThrow());
    }
}
