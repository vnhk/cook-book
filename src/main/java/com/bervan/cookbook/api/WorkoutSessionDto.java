package com.bervan.cookbook.api;

import com.bervan.cookbook.model.FitnessRecord;
import com.bervan.cookbook.model.WorkoutSession;
import com.bervan.core.model.FieldMapperConfig;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class WorkoutSessionDto implements BaseDTO<UUID>, FitnessRecord {
    private UUID id;
    private UUID operationId;
    private String name;
    private String planName;
    private LocalDate date;
    private Instant startedAt;
    private Instant finishedAt;
    private Instant restUntil;
    private boolean autoRest;
    private boolean vibrate;
    private int currentExercise;
    private Double kcal;
    private String notes;
    @FieldMapperConfig(targetFieldNames = "plan.id")
    private UUID planId;
    private List<WorkoutExerciseDto> items;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return WorkoutSession.class;
    }
}
