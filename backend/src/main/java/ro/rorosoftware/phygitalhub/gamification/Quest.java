package ro.rorosoftware.phygitalhub.gamification;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;

/** O misiune definită de firmă: „fă X de N ori” și primești XP și monede. */
@Entity
@Table(name = "quests")
public class Quest {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private int target;

    @Column(name = "xp_reward", nullable = false)
    private int xpReward;

    @Column(name = "coin_reward", nullable = false)
    private int coinReward;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestCriterion criterion = QuestCriterion.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private QuestPeriod period = QuestPeriod.ONCE;

    /** Doar pentru RECEIPT_MIN_RON: valoarea minimă a bonului. */
    @Column(name = "min_ron")
    private Integer minRon;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Quest() {
    }

    public Quest(String title, String description, int target, int xpReward, int coinReward,
                 QuestCriterion criterion, QuestPeriod period, Integer minRon) {
        this.id = UUID.randomUUID();
        this.criterion = criterion;
        this.period = period;
        this.minRon = criterion == QuestCriterion.RECEIPT_MIN_RON ? minRon : null;
        this.title = title;
        this.description = description;
        this.target = target;
        this.xpReward = xpReward;
        this.coinReward = coinReward;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public int getTarget() {
        return target;
    }

    public int getXpReward() {
        return xpReward;
    }

    public int getCoinReward() {
        return coinReward;
    }

    public QuestCriterion getCriterion() {
        return criterion;
    }

    public QuestPeriod getPeriod() {
        return period;
    }

    public Integer getMinRon() {
        return minRon;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
