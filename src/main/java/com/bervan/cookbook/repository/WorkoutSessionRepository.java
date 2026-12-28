package com.bervan.cookbook.repository;

import com.bervan.cookbook.model.WorkoutSession;
import com.bervan.history.model.BaseRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkoutSessionRepository extends BaseRepository<WorkoutSession, UUID> {
    Optional<WorkoutSession> findByOwners_IdAndDeletedFalseAndFinishedAtIsNull(UUID owner);

    @Query("""
            select w.date as date, sum(w.kcal) as kcal from WorkoutSession w join w.owners u
            where u.id = :owner and w.deleted = false and w.finishedAt is not null
            and w.kcal is not null and w.date between :start and :end
            group by w.date
            """)
    List<DailyTotal> totals(@Param("owner") UUID owner, @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            select w.id as id, w.operationId as operationId from WorkoutSession w join w.owners u
            where u.id = :owner and w.deleted = false
            """)
    List<WorkoutVersion> versions(@Param("owner") UUID owner);

    interface WorkoutVersion {
        UUID getId();
        UUID getOperationId();
    }

    interface DailyTotal {
        LocalDate getDate();
        Double getKcal();
    }
}
