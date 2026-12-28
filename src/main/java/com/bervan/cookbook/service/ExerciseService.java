package com.bervan.cookbook.service;

import com.bervan.common.search.SearchService;
import com.bervan.common.service.AuthService;
import com.bervan.common.service.BaseService;
import com.bervan.cookbook.model.Exercise;
import com.bervan.cookbook.model.TrackingMode;
import com.bervan.cookbook.repository.ExerciseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.bervan.cookbook.model.TrackingMode.*;
import static com.bervan.cookbook.service.FitnessAccess.*;

@Service
public class ExerciseService extends BaseService<UUID, Exercise> {
    private final ExerciseRepository exercises;
    private final FitnessAccess access;

    public ExerciseService(ExerciseRepository exercises, SearchService search, FitnessAccess access) {
        super(exercises, search);
        this.exercises = exercises;
        this.access = access;
    }

    @Override
    public Exercise save(Exercise exercise) {
        require(exercise.getName() != null && !exercise.getName().isBlank(), "exercise name");
        require(exercise.getMode() != null && validNumber(exercise.getRestSeconds()), "exercise settings");
        return super.save(exercise);
    }

    @Override
    public void delete(Exercise exercise) {
        conflict(exercises.usedInPlan(exercise.getId()) || exercises.usedInWorkout(exercise.getId()));
        super.delete(exercise);
    }

    Exercise reference(UUID id) {
        require(id != null, "exercise ID");
        return loadById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Unknown exercise"));
    }

    @Transactional
    public void initializeLibrary() {
        access.lockOwner();
        if (exercises.existsByOwners_Id(AuthService.getLoggedUserId())) return;
        starter("Bench press", "Chest", "Barbell", WEIGHT_REPS);
        starter("Squat", "Legs", "Barbell", WEIGHT_REPS);
        starter("Deadlift", "Back", "Barbell", WEIGHT_REPS);
        starter("Push-up", "Chest", "Bodyweight", REPS);
        starter("Pull-up", "Back", "Bar", ADDED_KG);
        for (String activity : new String[]{"Running", "Cycling", "Walking", "Mobility"})
            starter(activity, "Full body", "Outdoor", CARDIO);
        starter("Plank", "Core", "Bodyweight", DURATION);
    }

    private void starter(String name, String muscle, String equipment, TrackingMode mode) {
        Exercise exercise = new Exercise();
        exercise.setOperationId(UUID.randomUUID());
        exercise.setName(name);
        exercise.setMuscle(muscle);
        exercise.setEquipment(equipment);
        exercise.setMode(mode);
        exercise.setRestSeconds(90);
        exercise.setInstructions("");
        exercise.setSecondary("");
        exercise.setNotes("");
        save(exercise);
    }
}
