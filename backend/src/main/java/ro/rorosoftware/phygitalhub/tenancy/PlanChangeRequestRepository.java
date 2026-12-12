package ro.rorosoftware.phygitalhub.tenancy;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanChangeRequestRepository extends JpaRepository<PlanChangeRequest, UUID> {

    List<PlanChangeRequest> findTop20ByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    Optional<PlanChangeRequest> findFirstByTenantIdAndStatus(UUID tenantId, PlanChangeRequest.Status status);

    List<PlanChangeRequest> findByStatusOrderByCreatedAtAsc(PlanChangeRequest.Status status);

    List<PlanChangeRequest> findTop100ByOrderByCreatedAtDesc();
}
