package com.bervan.cookbook.api;

import com.bervan.cookbook.model.WorkoutSet;
import com.bervan.cookbook.model.SetKind;
import com.bervan.cookbook.model.Effort;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class WorkoutSetDto implements BaseDTO<UUID> {
    private UUID id;
    private double kg;
    private int reps;
    private double seconds;
    private Double km;
    private String route;
    private SetKind kind;
    private Effort effort;
    private boolean lastRecorded;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return WorkoutSet.class;
    }
}
