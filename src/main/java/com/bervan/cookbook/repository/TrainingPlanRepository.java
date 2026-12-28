package com.bervan.cookbook.repository;

import com.bervan.cookbook.model.TrainingPlan;
import com.bervan.history.model.BaseRepository;

import java.util.List;
import java.util.UUID;

public interface TrainingPlanRepository extends BaseRepository<TrainingPlan, UUID> {
    List<TrainingPlan> findByOwners_IdAndDeletedFalseAndActiveTrue(UUID owner);
}
