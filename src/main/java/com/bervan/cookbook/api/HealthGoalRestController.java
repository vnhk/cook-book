package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.HealthGoal;
import com.bervan.cookbook.service.HealthGoalService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Transactional
@RequestMapping("/api/cook-book/health-goals")
public class HealthGoalRestController extends FitnessController<HealthGoal, HealthGoalDto> {

    public HealthGoalRestController(HealthGoalService service, BervanDTOMapper mapper,
                                    EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, access, HealthGoal.class, HealthGoalDto.class);
    }
}
