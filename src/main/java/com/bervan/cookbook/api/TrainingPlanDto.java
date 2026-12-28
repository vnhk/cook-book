package com.bervan.cookbook.api;

import com.bervan.cookbook.model.FitnessRecord;
import com.bervan.cookbook.model.TrainingPlan;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class TrainingPlanDto implements BaseDTO<UUID>, FitnessRecord {
    private UUID id;
    private UUID operationId;
    private String name;
    private int nextDay;
    private LocalDate nextDate;
    private boolean weekly;
    private boolean archived;
    private boolean active;
    private List<TrainingPlanDayDto> days;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return TrainingPlan.class;
    }
}
