package ro.rorosoftware.phygitalhub.identity;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Toate interogările sunt filtrate automat pe tenantul curent (@TenantId). */
public interface TenantMembershipRepository extends JpaRepository<TenantMembership, UUID> {

    Optional<TenantMembership> findByUserId(UUID userId);
}
