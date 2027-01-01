package com.bervan.cookbook.service;

import com.bervan.common.onevalue.OneValue;
import com.bervan.common.onevalue.OneValueRepository;
import com.bervan.common.search.SearchService;
import com.bervan.common.service.AuthService;
import com.bervan.common.service.BaseService;
import com.bervan.cookbook.api.ExerciseDto;
import com.bervan.cookbook.model.Exercise;
import com.bervan.cookbook.model.TrackingMode;
import com.bervan.cookbook.repository.ExerciseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.bervan.cookbook.model.TrackingMode.*;
import static com.bervan.cookbook.service.FitnessAccess.*;

@Service
public class ExerciseService extends BaseService<UUID, Exercise> {
    private final ExerciseRepository exercises;
    private final FitnessAccess access;
    private final OneValueRepository preferences;
    private static final String SETS = "fitness.defaultSets.";

    public ExerciseService(ExerciseRepository exercises, SearchService search, FitnessAccess access,
                           OneValueRepository preferences) {
        super(exercises, search);
        this.exercises = exercises;
        this.access = access;
        this.preferences = preferences;
    }

    public void loadDefaults(List<ExerciseDto> rows) {
        if (rows.isEmpty()) return;
        var keys = rows.stream().map(row -> SETS + row.getId()).toList();
        var values = preferences.findByNameInAndOwnersIdAndDeletedFalse(keys, AuthService.getLoggedUserId())
                .stream().collect(Collectors.toMap(OneValue::getName, Function.identity()));
        for (var row : rows) {
            var value = values.get(SETS + row.getId());
            if (value != null) row.setDefaultSets(Integer.valueOf(value.getContent()));
        }
    }

    // The controller holds the owner's write lock for the exercise and its preference.
    public void saveDefaults(ExerciseDto row, Integer count) {
        if (count == null) {
            loadDefaults(List.of(row));
            return;
        }
        require(count > 0, "default sets");
        String key = SETS + row.getId();
        var existing = preferences.findByNameInAndOwnersIdAndDeletedFalse(List.of(key), AuthService.getLoggedUserId());
        var value = existing.isEmpty() ? OneValue.of(key, null) : existing.get(0);
        if (!count.toString().equals(value.getContent())) {
            value.setContent(count.toString());
            preferences.save(value);
        }
        row.setDefaultSets(count);
    }

    @Override
    public Exercise save(Exercise exercise) {
        require(exercise.getName() != null && !exercise.getName().isBlank(), "exercise name");
        require(exercise.getMode() != null && validNumber(exercise.getRestSeconds()), "exercise settings");
        return super.save(exercise);
    }

    @Override
    public void delete(Exercise exercise) {
        conflict(exercises.usedInPlan(exercise.getId()) || exercises.usedInWorkout(exercise.getId())
                || exercises.usedInGoal(exercise.getId()));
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
