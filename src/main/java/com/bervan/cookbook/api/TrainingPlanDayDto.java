package com.bervan.cookbook.api;

import com.bervan.cookbook.model.TrainingPlanDay;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class TrainingPlanDayDto implements BaseDTO<UUID> {
    private UUID id;
    private String name;
    private List<TrainingPlanExerciseDto> items;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return TrainingPlanDay.class;
    }
}
