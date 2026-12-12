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
import jakarta.persistence.Version;

import org.hibernate.annotations.TenantId;

/** Progresul unui client la un quest. */
@Entity
@Table(name = "quest_progress")
public class QuestProgress {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "quest_id", nullable = false, updatable = false)
    private UUID questId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    /** Intervalul la care se referă progresul: ONCE, 2026-W50 sau 2026-12. */
    @Column(name = "period_key", nullable = false, updatable = false, length = 10)
    private String periodKey;

    @Column(nullable = false)
    private int progress;

    @Version
    private long version;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QuestProgress() {
    }

    public QuestProgress(UUID questId, UUID userId, String periodKey) {
        this.id = UUID.randomUUID();
        this.periodKey = periodKey;
        this.questId = questId;
        this.userId = userId;
        this.updatedAt = Instant.now();
    }

    /** Adaugă {@code step} la progres; întoarce true dacă exact acum s-a terminat questul. */
    public boolean advance(int step, int target) {
        if (completedAt != null || step <= 0) {
            return false;
        }
        progress = Math.min(target, progress + step);
        updatedAt = Instant.now();
        if (progress >= target) {
            completedAt = updatedAt;
            return true;
        }
        return false;
    }

    public UUID getQuestId() {
        return questId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getPeriodKey() {
        return periodKey;
    }

    public int getProgress() {
        return progress;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
