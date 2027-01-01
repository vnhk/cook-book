package com.bervan.cookbook.api;

import com.bervan.cookbook.model.FitnessRecord;
import com.bervan.cookbook.model.PerformanceGoal;
import com.bervan.cookbook.model.PerformanceGoal.Metric;
import com.bervan.cookbook.model.PerformanceGoal.Interval;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
public class PerformanceGoalDto implements BaseDTO<UUID>, FitnessRecord {
    private UUID id;
    private UUID operationId;
    private Metric metric;
    private Interval cadence;
    private UUID exerciseId;
    private String measurement;
    private LocalDate startDate;
    private LocalDate targetDate;
    private double targetValue;
    private Integer repetitions;
    private Integer maxSeconds;
    private boolean archived;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return PerformanceGoal.class;
    }
}
