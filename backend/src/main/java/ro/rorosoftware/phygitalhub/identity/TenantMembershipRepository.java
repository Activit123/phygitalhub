package ro.rorosoftware.phygitalhub.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Toate interogările sunt filtrate automat pe tenantul curent (@TenantId). */
public interface TenantMembershipRepository extends JpaRepository<TenantMembership, UUID> {

    Optional<TenantMembership> findByUserId(UUID userId);

    Optional<TenantMembership> findByMemberCode(String memberCode);

    List<TenantMembership> findTop200ByRoleOrderByXpDesc(MembershipRole role);

    List<TenantMembership> findByRoleInOrderByCreatedAtAsc(java.util.Collection<MembershipRole> roles);

    long countByRole(MembershipRole role);

    long countByRoleAndCreatedAtGreaterThanEqual(MembershipRole role, java.time.Instant since);

    // Actualizările în masă primesc tenantul explicit (nu ne bazăm doar pe @TenantId pentru UPDATE).

    /** Scade monedele doar dacă soldul ajunge (atomic, fără curse între două cereri). */
    @Modifying
    @Query("update TenantMembership m set m.coins = m.coins - :cost where m.tenantId = :tenantId and m.userId = :userId and m.coins >= :cost")
    int spendCoins(@Param("tenantId") UUID tenantId, @Param("userId") UUID userId, @Param("cost") int cost);

    @Modifying
    @Query("update TenantMembership m set m.coins = m.coins + :amount where m.tenantId = :tenantId and m.userId = :userId")
    int addCoins(@Param("tenantId") UUID tenantId, @Param("userId") UUID userId, @Param("amount") int amount);

    @Modifying
    @Query("update TenantMembership m set m.xp = m.xp + :amount where m.tenantId = :tenantId and m.userId = :userId")
    int addXp(@Param("tenantId") UUID tenantId, @Param("userId") UUID userId, @Param("amount") int amount);
}
