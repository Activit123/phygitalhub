package ro.rorosoftware.phygitalhub.gamification;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestRepository extends JpaRepository<Quest, UUID> {

    List<Quest> findByActiveTrueOrderByCreatedAtAsc();

    long countByActiveTrue();

    List<Quest> findAllByOrderByCreatedAtDesc();
}
