package com.bervan.cookbook.repository;

import com.bervan.cookbook.model.Exercise;
import com.bervan.history.model.BaseRepository;

import org.springframework.data.jpa.repository.Query;
import java.util.UUID;

public interface ExerciseRepository extends BaseRepository<Exercise, UUID> {
    boolean existsByOwners_Id(UUID owner);

    @Query("select count(e) > 0 from TrainingPlanExercise e where e.exercise.id = ?1 and e.deleted = false")
    boolean usedInPlan(UUID id);

    @Query("select count(e) > 0 from WorkoutExercise e where e.exercise.id = ?1 and e.deleted = false")
    boolean usedInWorkout(UUID id);

    @Query("select count(g) > 0 from PerformanceGoal g where g.exerciseId = ?1 and g.deleted = false")
    boolean usedInGoal(UUID id);
}
