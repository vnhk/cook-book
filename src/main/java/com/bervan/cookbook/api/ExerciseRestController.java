package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.Exercise;
import com.bervan.cookbook.service.ExerciseService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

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

    @Override
    public ResponseEntity<Page<ExerciseDto>> list(@RequestParam MultiValueMap<String, String> filters,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        var response = super.list(filters, page, size);
        if (response.getBody() != null) records.loadDefaults(response.getBody().getContent());
        return response;
    }

    @Override
    public ResponseEntity<ExerciseDto> get(@PathVariable UUID id) {
        var response = super.get(id);
        if (response.getBody() != null) records.loadDefaults(List.of(response.getBody()));
        return response;
    }

    @Override
    protected ResponseEntity<?> write(Exercise original, ExerciseDto input) {
        var response = super.write(original, input);
        if (response.getBody() instanceof ExerciseDto saved) records.saveDefaults(saved, input.getDefaultSets());
        return response;
    }

    @PostMapping("/starters")
    public ResponseEntity<Void> initializeLibrary() {
        records.initializeLibrary();
        return ResponseEntity.noContent().build();
    }
}
