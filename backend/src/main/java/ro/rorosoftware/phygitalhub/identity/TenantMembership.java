package ro.rorosoftware.phygitalhub.identity;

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

/** Legătura utilizator - firmă, cu rolul lui acolo. Izolată pe tenant ca orice entitate de business. */
@Entity
@Table(name = "tenant_memberships")
public class TenantMembership {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MembershipRole role;

    /** Codul de pe cardul QR al clientului, scanat sau tastat la casă. Unic în firmă. */
    @Column(name = "member_code", nullable = false, updatable = false, length = 12)
    private String memberCode;

    @Column(nullable = false)
    private int coins;

    @Column(nullable = false)
    private int xp;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TenantMembership() {
    }

    public TenantMembership(UUID userId, MembershipRole role) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.role = role;
        this.memberCode = Codes.random(8);
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getUserId() {
        return userId;
    }

    public MembershipRole getRole() {
        return role;
    }

    public String getMemberCode() {
        return memberCode;
    }

    public int getCoins() {
        return coins;
    }

    public int getXp() {
        return xp;
    }


    public Instant getCreatedAt() {
        return createdAt;
    }
}
