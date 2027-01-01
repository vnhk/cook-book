package com.bervan.cookbook.service;

import com.bervan.common.search.SearchService;
import com.bervan.common.service.BaseService;
import com.bervan.cookbook.model.PerformanceGoal;
import com.bervan.cookbook.model.TrackingMode;
import com.bervan.cookbook.repository.PerformanceGoalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.bervan.cookbook.model.PerformanceGoal.Metric.*;
import static com.bervan.cookbook.service.FitnessAccess.require;

@Service
public class PerformanceGoalService extends BaseService<UUID, PerformanceGoal> {
    private final ExerciseService library;

    public PerformanceGoalService(PerformanceGoalRepository goals, SearchService search, ExerciseService library) {
        super(goals, search);
        this.library = library;
    }

    @Override
    @Transactional
    public PerformanceGoal save(PerformanceGoal goal) {
        if (!goal.isDeleted()) validate(goal);
        return super.save(goal);
    }

    private void validate(PerformanceGoal goal) {
        var metric = goal.getMetric();
        var target = goal.getTargetValue();
        require(metric != null && goal.getStartDate() != null && (goal.getTargetDate() == null
                || !goal.getTargetDate().isBefore(goal.getStartDate())), "goal dates or metric");
        boolean workout = metric == WORKOUTS || metric == TRAINING_DAYS || metric == WORKOUT_TIME;
        boolean recurring = workout || switch (metric) {
            case TOTAL_DISTANCE, TOTAL_DURATION, TOTAL_REPS -> true;
            default -> false;
        };
        require(recurring == (goal.getCadence() != null), "goal period");
        require(Double.isFinite(target) && (target > 0 || metric == ASSISTANCE && target == 0), "target");
        switch (metric) {
            case WORKOUTS, TRAINING_DAYS, WORKOUT_TIME, PACE, REPS, TOTAL_REPS, DURATION, TOTAL_DURATION ->
                    require(target == Math.rint(target), "whole units");
        }
        if (metric == TRAINING_DAYS) {
            int maxDays = switch (goal.getCadence()) {
                case WEEK -> 7;
                case MONTH -> 31;
                case YEAR -> 366;
            };
            require(target <= maxDays, "training days per period");
        }
        var reps = goal.getRepetitions();
        require(metric == LOAD || metric == ASSISTANCE ? reps != null && reps > 0 : reps == null, "repetitions");
        var seconds = goal.getMaxSeconds();
        require(seconds == null || metric == DISTANCE && seconds > 0, "time limit");
        if (metric == INCREASE || metric == DECREASE) {
            require(goal.getExerciseId() == null && goal.getMeasurement() != null
                    && !goal.getMeasurement().isBlank(), "measurement");
            goal.setMeasurement(goal.getMeasurement().strip());
            return;
        }
        require(goal.getMeasurement() == null, "measurement");
        if (workout) {
            require(goal.getExerciseId() == null, "workout goal");
            return;
        }
        var mode = library.reference(goal.getExerciseId()).getMode();
        require(switch (metric) {
            case LOAD -> mode == TrackingMode.WEIGHT_REPS || mode == TrackingMode.ADDED_KG;
            case ASSISTANCE -> mode == TrackingMode.ASSISTED_KG;
            case REPS, TOTAL_REPS -> mode != TrackingMode.DURATION && mode != TrackingMode.CARDIO;
            case DURATION, TOTAL_DURATION -> mode == TrackingMode.DURATION || mode == TrackingMode.CARDIO;
            case SPEED, PACE, DISTANCE, TOTAL_DISTANCE -> mode == TrackingMode.CARDIO;
            default -> false;
        }, "exercise tracking mode");
    }
}
