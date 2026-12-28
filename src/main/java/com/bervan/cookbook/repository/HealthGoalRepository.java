package com.bervan.cookbook.repository;

import com.bervan.cookbook.model.HealthGoal;
import com.bervan.cookbook.model.GoalStatus;
import com.bervan.history.model.BaseRepository;

import java.util.List;
import java.util.UUID;

public interface HealthGoalRepository extends BaseRepository<HealthGoal, UUID> {
    List<HealthGoal> findByOwners_IdAndDeletedFalseAndStatus(UUID owner, GoalStatus status);
}
