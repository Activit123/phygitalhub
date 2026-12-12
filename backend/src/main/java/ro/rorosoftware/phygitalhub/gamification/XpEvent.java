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

/** XP primit (pentru clasamentul lunii). */
@Entity
@Table(name = "xp_events")
public class XpEvent {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false, updatable = false)
    private int amount;

    @Column(nullable = false, updatable = false, length = 200)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected XpEvent() {
    }

    public XpEvent(UUID userId, int amount, String reason) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.amount = amount;
        this.reason = reason;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getUserId() {
        return userId;
    }

    public int getAmount() {
        return amount;
    }
}
