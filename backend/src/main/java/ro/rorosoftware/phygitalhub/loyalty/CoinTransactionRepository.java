package ro.rorosoftware.phygitalhub.loyalty;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CoinTransactionRepository extends JpaRepository<CoinTransaction, UUID> {

    List<CoinTransaction> findTop20ByUserIdOrderByCreatedAtDesc(UUID userId);

    /** Bonurile de la casă au motivul „Bon de N lei” (vezi LoyaltyService.registerReceipt). */
    List<CoinTransaction> findByReasonStartingWithAndCreatedAtGreaterThanEqual(String prefix, java.time.Instant since);

    @org.springframework.data.jpa.repository.Query(
            "select coalesce(sum(t.amount), 0) from CoinTransaction t where t.amount > 0 and t.createdAt >= :since")
    long coinsIssuedSince(@org.springframework.data.repository.query.Param("since") java.time.Instant since);
}
