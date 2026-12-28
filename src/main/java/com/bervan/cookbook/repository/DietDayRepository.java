package com.bervan.cookbook.repository;

import com.bervan.cookbook.model.DietDay;
import com.bervan.history.model.BaseRepository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Set;
import java.util.UUID;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DietDayRepository extends BaseRepository<DietDay, UUID> {
    List<DietDay> findByOwners_IdAndDeletedFalseAndDateBetweenOrderByDateAsc(
            UUID owner, LocalDate from, LocalDate to);

    Optional<DietDay> findFirstByOwners_IdAndDeletedFalseAndTargetKcalIsNotNullAndDateBetweenOrderByDateDesc(
            UUID owner, LocalDate from, LocalDate to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<DietDay> findByOwners_IdAndDeletedFalseAndDateInOrderByDateAsc(UUID owner, Set<LocalDate> dates);

    List<DietDay> findByOwners_IdAndDeletedFalseAndActivityReviewIdIsNotNullOrderByDateAsc(UUID owner);

    interface WeighIn {
        LocalDate getDate();
        Double getKg();
    }

    @Query("""
            select d.date as date, d.weightKg as kg from DietDay d join d.owners u
            where u.id = :owner and d.deleted = false and d.weightKg is not null
            and d.date between :from and :to order by d.date
            """)
    List<WeighIn> weights(@Param("owner") UUID owner, @Param("from") LocalDate from, @Param("to") LocalDate to);

}
