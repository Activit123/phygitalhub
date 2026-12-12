package ro.rorosoftware.phygitalhub.loyalty;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CoinTransactionRepository extends JpaRepository<CoinTransaction, UUID> {

    List<CoinTransaction> findTop20ByUserIdOrderByCreatedAtDesc(UUID userId);
}
