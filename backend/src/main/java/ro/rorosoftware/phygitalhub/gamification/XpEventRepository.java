package ro.rorosoftware.phygitalhub.gamification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface XpEventRepository extends JpaRepository<XpEvent, UUID> {

    interface UserXp {
        UUID getUserId();

        Long getTotal();
    }

    @Query("select e.userId as userId, sum(e.amount) as total from XpEvent e where e.createdAt >= :since "
            + "group by e.userId order by sum(e.amount) desc")
    List<UserXp> totalsSince(@Param("since") Instant since);
}
