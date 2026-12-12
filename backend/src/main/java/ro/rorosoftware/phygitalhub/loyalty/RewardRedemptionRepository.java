package ro.rorosoftware.phygitalhub.loyalty;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RewardRedemptionRepository extends JpaRepository<RewardRedemption, UUID> {

    Optional<RewardRedemption> findByCode(String code);

    long countByCreatedAtGreaterThanEqual(java.time.Instant since);

    List<RewardRedemption> findTop20ByUserIdOrderByCreatedAtDesc(UUID userId);
}
