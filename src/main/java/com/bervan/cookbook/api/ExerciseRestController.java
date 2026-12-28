package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.controller.BaseOwnedController;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.Exercise;
import com.bervan.cookbook.service.ExerciseService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@Transactional
@RequestMapping("/api/cook-book/exercises")
public class ExerciseRestController extends BaseOwnedController<Exercise, UUID> {
    private final FitnessAccess access;
    private final ExerciseService records;

    public ExerciseRestController(ExerciseService service, BervanDTOMapper mapper,
                                EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, "Exercise");
        this.access = access;
        this.records = service;
    }

    @GetMapping
    public ResponseEntity<Page<ExerciseDto>> list(@RequestParam MultiValueMap<String, String> filters,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return super.search(filters, page, size, ExerciseDto.class, Exercise.class);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ExerciseDto> get(@PathVariable UUID id) {
        return super.getById(id, ExerciseDto.class);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody ExerciseDto input) {
        if (access.isCreateRetry(Exercise.class, input)) return get(input.getId());
        return super.create(input);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody ExerciseDto input,
            @RequestHeader("X-Previous-Operation") UUID expected) {
        var original = access.forUpdate(Exercise.class, id, input, expected);
        if (original.getOperationId().equals(input.getOperationId())) return get(id);
        return super.update(input);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> remove(@PathVariable UUID id, @RequestHeader("X-Previous-Operation") UUID expected) {
        access.checkDelete(Exercise.class, id, expected);
        return super.delete(id);
    }

    @PostMapping("/starters")
    public ResponseEntity<Void> initializeLibrary() {
        records.initializeLibrary();
        return ResponseEntity.noContent().build();
    }
}
