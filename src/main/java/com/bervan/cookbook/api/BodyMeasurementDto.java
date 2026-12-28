package com.bervan.cookbook.api;

import com.bervan.cookbook.model.BodyMeasurement;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class BodyMeasurementDto implements BaseDTO<UUID> {
    private UUID id;
    private String name;
    private double cm;

    @Override
    public Class<? extends BaseModel<UUID>> dtoTarget() {
        return BodyMeasurement.class;
    }
}
