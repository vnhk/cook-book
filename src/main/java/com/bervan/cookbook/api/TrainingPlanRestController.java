package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.controller.BaseOwnedController;
import com.bervan.common.controller.ValidationErrorResponse;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.TrainingPlan;
import com.bervan.cookbook.service.TrainingPlanService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@Transactional
@RequestMapping("/api/cook-book/training-plans")
public class TrainingPlanRestController extends BaseOwnedController<TrainingPlan, UUID> {
    private final FitnessAccess access;
    private final TrainingPlanService records;

    public TrainingPlanRestController(TrainingPlanService service, BervanDTOMapper mapper,
                                EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, "TrainingPlan");
        this.access = access;
        this.records = service;
    }

    @GetMapping
    public ResponseEntity<Page<TrainingPlanDto>> list(@RequestParam MultiValueMap<String, String> filters,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return super.search(filters, page, size, TrainingPlanDto.class, TrainingPlan.class);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TrainingPlanDto> get(@PathVariable UUID id) {
        return super.getById(id, TrainingPlanDto.class);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody TrainingPlanDto input) {
        if (access.isCreateRetry(TrainingPlan.class, input)) return get(input.getId());
        return write(new TrainingPlan(), input);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody TrainingPlanDto input,
            @RequestHeader("X-Previous-Operation") UUID expected) {
        var original = access.forUpdate(TrainingPlan.class, id, input, expected);
        if (original.getOperationId().equals(input.getOperationId())) return get(id);
        return write(original, input);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> remove(@PathVariable UUID id, @RequestHeader("X-Previous-Operation") UUID expected) {
        access.checkDelete(TrainingPlan.class, id, expected);
        return super.delete(id);
    }

    private ResponseEntity<?> write(TrainingPlan original, TrainingPlanDto input) {
        var saved = records.savePlan(original, input);
        var errors = validator.validateAll("TrainingPlan", saved);
        if (!errors.isEmpty()) {
            org.springframework.transaction.interceptor.TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return ResponseEntity.badRequest().body(new ValidationErrorResponse(errors));
        }
        return ResponseEntity.ok(super.map(saved, TrainingPlanDto.class));
    }
}
