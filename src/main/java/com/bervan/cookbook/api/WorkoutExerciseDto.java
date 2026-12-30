package com.bervan.cookbook.api;

import com.bervan.cookbook.model.WorkoutExercise;
import com.bervan.cookbook.model.Effort;
import com.bervan.cookbook.model.TrackingMode;
import com.bervan.cookbook.model.ProgressionDecision;
import com.bervan.core.model.FieldMapperConfig;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties({"notes", "supersetGroup"})
@Getter
@Setter
public class WorkoutExerciseDto implements BaseDTO<UUID> {
    private UUID id;
    private int targetSets;
    private int minReps;
    private int maxReps;
    private double targetKg;
    private double targetSeconds;
    private double restSeconds;
    private double loadStep;
    private Effort effortLimit;
    private String exerciseName;
    private String muscle;
    private String secondary;
    private String equipment;
    private String instructions;
    private String cues;
    private TrackingMode mode;
    private ProgressionDecision decision;
    private boolean skipped;
    @FieldMapperConfig(targetFieldNames = "exercise.id")
    private UUID exerciseId;
    private List<WorkoutSetDto> sets;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return WorkoutExercise.class;
    }
}
