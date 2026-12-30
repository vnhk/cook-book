package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.Exercise;
import com.bervan.cookbook.service.ExerciseService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Transactional
@RequestMapping("/api/cook-book/exercises")
public class ExerciseRestController extends FitnessController<Exercise, ExerciseDto> {
    private final ExerciseService records;

    public ExerciseRestController(ExerciseService service, BervanDTOMapper mapper,
                                  EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, access, Exercise.class, ExerciseDto.class);
        this.records = service;
    }

    @PostMapping("/starters")
    public ResponseEntity<Void> initializeLibrary() {
        records.initializeLibrary();
        return ResponseEntity.noContent().build();
    }
}
