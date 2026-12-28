package com.bervan.cookbook.api;

import com.bervan.cookbook.model.FitnessRecord;
import com.bervan.cookbook.model.HealthCheckIn;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class HealthCheckInDto implements BaseDTO<UUID>, FitnessRecord {
    private UUID id;
    private UUID operationId;
    private LocalDate date;
    private Double sleepHours;
    private Double energy;
    private Double soreness;
    private Double waistCm;
    private String notes;
    private List<BodyMeasurementDto> measurements;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return HealthCheckIn.class;
    }
}
