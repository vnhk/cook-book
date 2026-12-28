package com.bervan.cookbook.api;

import com.bervan.cookbook.model.TrainingPlanExercise;
import com.bervan.cookbook.model.Effort;
import com.bervan.core.model.FieldMapperConfig;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class TrainingPlanExerciseDto implements BaseDTO<UUID> {
    private UUID id;
    private int targetSets;
    private int minReps;
    private int maxReps;
    private double targetKg;
    private double targetSeconds;
    private double restSeconds;
    private String notes;
    private String supersetGroup;
    private double loadStep;
    private Effort effortLimit;
    @FieldMapperConfig(targetFieldNames = "exercise.id")
    private UUID exerciseId;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return TrainingPlanExercise.class;
    }
}
