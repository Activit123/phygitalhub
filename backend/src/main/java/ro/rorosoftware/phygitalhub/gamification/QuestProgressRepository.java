package ro.rorosoftware.phygitalhub.gamification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestProgressRepository extends JpaRepository<QuestProgress, UUID> {

    List<QuestProgress> findByUserId(UUID userId);

    long countByCompletedAtGreaterThanEqual(java.time.Instant since);

    Optional<QuestProgress> findByQuestIdAndUserIdAndPeriodKey(UUID questId, UUID userId, String periodKey);
}
