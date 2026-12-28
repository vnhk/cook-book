package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.controller.BaseOwnedController;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.HealthGoal;
import com.bervan.cookbook.service.HealthGoalService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@Transactional
@RequestMapping("/api/cook-book/health-goals")
public class HealthGoalRestController extends BaseOwnedController<HealthGoal, UUID> {
    private final FitnessAccess access;

    public HealthGoalRestController(HealthGoalService service, BervanDTOMapper mapper,
                                EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, "HealthGoal");
        this.access = access;
    }

    @GetMapping
    public ResponseEntity<Page<HealthGoalDto>> list(@RequestParam MultiValueMap<String, String> filters,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return super.search(filters, page, size, HealthGoalDto.class, HealthGoal.class);
    }

    @GetMapping("/{id}")
    public ResponseEntity<HealthGoalDto> get(@PathVariable UUID id) {
        return super.getById(id, HealthGoalDto.class);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody HealthGoalDto input) {
        if (access.isCreateRetry(HealthGoal.class, input)) return get(input.getId());
        return super.create(input);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody HealthGoalDto input,
            @RequestHeader("X-Previous-Operation") UUID expected) {
        var original = access.forUpdate(HealthGoal.class, id, input, expected);
        if (original.getOperationId().equals(input.getOperationId())) return get(id);
        return super.update(input);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> remove(@PathVariable UUID id, @RequestHeader("X-Previous-Operation") UUID expected) {
        access.checkDelete(HealthGoal.class, id, expected);
        return super.delete(id);
    }
}
