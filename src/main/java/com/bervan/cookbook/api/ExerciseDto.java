package com.bervan.cookbook.api;

import com.bervan.cookbook.model.FitnessRecord;
import com.bervan.cookbook.model.Exercise;
import com.bervan.cookbook.model.TrackingMode;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class ExerciseDto implements BaseDTO<UUID>, FitnessRecord {
    private UUID id;
    private UUID operationId;
    private String name;
    private String muscle;
    private String secondary;
    private String equipment;
    private String instructions;
    private String notes;
    private TrackingMode mode;
    private double restSeconds;
    private Integer defaultSets;
    private boolean favorite;
    private boolean archived;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return Exercise.class;
    }
}
