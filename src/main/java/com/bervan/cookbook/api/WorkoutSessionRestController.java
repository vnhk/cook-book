package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.WorkoutSession;
import com.bervan.cookbook.repository.WorkoutSessionRepository;
import com.bervan.cookbook.service.WorkoutSessionService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Transactional
@RequestMapping("/api/cook-book/workouts")
public class WorkoutSessionRestController extends FitnessController<WorkoutSession, WorkoutSessionDto> {
    private final WorkoutSessionService records;

    public WorkoutSessionRestController(WorkoutSessionService service, BervanDTOMapper mapper,
                                        EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, access, WorkoutSession.class, WorkoutSessionDto.class);
        this.records = service;
    }

    @GetMapping("/versions")
    public List<WorkoutSessionRepository.WorkoutVersion> versions() {
        return records.versions();
    }

    @Override
    protected ResponseEntity<?> write(WorkoutSession original, WorkoutSessionDto input) {
        var saved = records.saveWorkout(original == null ? new WorkoutSession() : original, input);
        return validateSaved(saved);
    }
}
