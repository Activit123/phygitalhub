package ro.rorosoftware.phygitalhub.tenancy;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * O firmă client (B2B) a platformei. Nu are {@code @TenantId}: tabelul de tenanți
 * aparține platformei, nu unui tenant.
 */
@Entity
@Table(name = "tenants")
public class Tenant {

    @Id
    private UUID id;

    /** Identificator scurt, folosit în subdomeniu (ex. la-barlog.phygitalhub.app). */
    @Column(nullable = false, unique = true, length = 63)
    private String slug;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TenantStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionPlan plan;

    @Embedded
    private TenantBranding branding;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "tenant_modules", joinColumns = @JoinColumn(name = "tenant_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "module", nullable = false, length = 40)
    private Set<PlatformModule> modules = EnumSet.noneOf(PlatformModule.class);

    /** Câte monede primește clientul pentru fiecare leu de pe bon. */
    @Column(name = "coins_per_ron", nullable = false)
    private int coinsPerRon = 1;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Tenant() {
    }

    public Tenant(String slug, String name, SubscriptionPlan plan, TenantBranding branding, Set<PlatformModule> modules) {
        this.id = UUID.randomUUID();
        this.slug = slug;
        this.name = name;
        this.plan = plan;
        this.branding = branding;
        this.status = TenantStatus.ACTIVE;
        if (modules != null && !modules.isEmpty()) {
            this.modules = EnumSet.copyOf(modules);
        }
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public boolean isActive() {
        return status == TenantStatus.ACTIVE;
    }

    public boolean hasModule(PlatformModule module) {
        return modules.contains(module);
    }

    public int getCoinsPerRon() {
        return coinsPerRon;
    }

    public UUID getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }

    public TenantStatus getStatus() {
        return status;
    }

    public SubscriptionPlan getPlan() {
        return plan;
    }

    public TenantBranding getBranding() {
        return branding;
    }

    public Set<PlatformModule> getModules() {
        return modules;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setStatus(TenantStatus status) {
        this.status = status;
    }

    public void setPlan(SubscriptionPlan plan) {
        this.plan = plan;
    }

    public void setBranding(TenantBranding branding) {
        this.branding = branding;
    }

    public void setModules(Set<PlatformModule> modules) {
        this.modules.clear();
        if (modules != null) {
            this.modules.addAll(modules);
        }
    }

    public void setCoinsPerRon(int coinsPerRon) {
        this.coinsPerRon = coinsPerRon;
    }
}
