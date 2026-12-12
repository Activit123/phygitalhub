package ro.rorosoftware.phygitalhub.loyalty;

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

/** Un premiu cumpărat de client: are un cod scurt pe care personalul îl validează o singură dată. */
@Entity
@Table(name = "reward_redemptions")
public class RewardRedemption {

    public enum Status { ISSUED, USED }

    @Id
    private UUID id;

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "reward_id", nullable = false, updatable = false)
    private UUID rewardId;

    @Column(nullable = false, updatable = false, length = 12)
    private String code;

    @Column(nullable = false, updatable = false)
    private int cost;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.ISSUED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "used_by")
    private UUID usedBy;

    protected RewardRedemption() {
    }

    public RewardRedemption(UUID userId, UUID rewardId, String code, int cost) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.rewardId = rewardId;
        this.code = code;
        this.cost = cost;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public void markUsed(UUID staffId) {
        if (status != Status.ISSUED) {
            throw new IllegalStateException("Codul a fost deja folosit");
        }
        status = Status.USED;
        usedAt = Instant.now();
        usedBy = staffId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getRewardId() {
        return rewardId;
    }

    public String getCode() {
        return code;
    }

    public int getCost() {
        return cost;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }
}
