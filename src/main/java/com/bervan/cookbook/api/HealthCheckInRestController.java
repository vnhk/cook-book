package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.HealthCheckIn;
import com.bervan.cookbook.service.HealthCheckInService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Transactional
@RequestMapping("/api/cook-book/health-check-ins")
public class HealthCheckInRestController extends FitnessController<HealthCheckIn, HealthCheckInDto> {
    private final HealthCheckInService records;

    public HealthCheckInRestController(HealthCheckInService service, BervanDTOMapper mapper,
                                       EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, access, HealthCheckIn.class, HealthCheckInDto.class);
        this.records = service;
    }

    @Override
    protected ResponseEntity<?> write(HealthCheckIn original, HealthCheckInDto input) {
        var saved = records.saveCheck(original == null ? new HealthCheckIn() : original, input);
        return validateSaved(saved);
    }
}
