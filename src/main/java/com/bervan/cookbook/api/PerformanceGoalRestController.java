package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.PerformanceGoal;
import com.bervan.cookbook.service.PerformanceGoalService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Transactional
@RequestMapping("/api/cook-book/performance-goals")
public class PerformanceGoalRestController extends FitnessController<PerformanceGoal, PerformanceGoalDto> {

    public PerformanceGoalRestController(PerformanceGoalService service, BervanDTOMapper mapper,
                                    EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, access, PerformanceGoal.class, PerformanceGoalDto.class);
    }
}
