package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.TrainingPlan;
import com.bervan.cookbook.service.TrainingPlanService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Transactional
@RequestMapping("/api/cook-book/training-plans")
public class TrainingPlanRestController extends FitnessController<TrainingPlan, TrainingPlanDto> {
    private final TrainingPlanService records;

    public TrainingPlanRestController(TrainingPlanService service, BervanDTOMapper mapper,
                                      EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, access, TrainingPlan.class, TrainingPlanDto.class);
        this.records = service;
    }

    @Override
    protected ResponseEntity<?> write(TrainingPlan original, TrainingPlanDto input) {
        var saved = records.savePlan(original == null ? new TrainingPlan() : original, input);
        return validateSaved(saved);
    }
}
