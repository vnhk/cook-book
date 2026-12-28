package com.bervan.cookbook.api;

import com.bervan.cookbook.model.FitnessRecord;
import com.bervan.cookbook.model.HealthGoal;
import com.bervan.cookbook.model.GoalDirection;
import com.bervan.cookbook.model.GoalStatus;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
public class HealthGoalDto implements BaseDTO<UUID>, FitnessRecord {
    private UUID id;
    private UUID operationId;
    private GoalDirection direction;
    private LocalDate startDate;
    private LocalDate targetDate;
    private double baselineKg;
    private double targetKg;
    private Double upperKg;
    private GoalStatus status;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return HealthGoal.class;
    }
}
