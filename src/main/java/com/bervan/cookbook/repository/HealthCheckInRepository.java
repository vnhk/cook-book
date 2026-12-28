package com.bervan.cookbook.repository;

import com.bervan.cookbook.model.HealthCheckIn;
import com.bervan.history.model.BaseRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface HealthCheckInRepository extends BaseRepository<HealthCheckIn, UUID> {
    Optional<HealthCheckIn> findByOwners_IdAndDeletedFalseAndDate(UUID owner, LocalDate date);
}
