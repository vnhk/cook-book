package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.controller.BaseOwnedController;
import com.bervan.common.controller.ValidationErrorResponse;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.WorkoutSession;
import com.bervan.cookbook.repository.WorkoutSessionRepository;
import com.bervan.cookbook.service.WorkoutSessionService;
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
@RequestMapping("/api/cook-book/workouts")
public class WorkoutSessionRestController extends BaseOwnedController<WorkoutSession, UUID> {
    private final FitnessAccess access;
    private final WorkoutSessionService records;

    public WorkoutSessionRestController(WorkoutSessionService service, BervanDTOMapper mapper,
                                EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, "WorkoutSession");
        this.access = access;
        this.records = service;
    }

    @GetMapping
    public ResponseEntity<Page<WorkoutSessionDto>> list(@RequestParam MultiValueMap<String, String> filters,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return super.search(filters, page, size, WorkoutSessionDto.class, WorkoutSession.class);
    }

    @GetMapping("/versions")
    public List<WorkoutSessionRepository.WorkoutVersion> versions() {
        return records.versions();
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkoutSessionDto> get(@PathVariable UUID id) {
        return super.getById(id, WorkoutSessionDto.class);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody WorkoutSessionDto input) {
        if (access.isCreateRetry(WorkoutSession.class, input)) return get(input.getId());
        return write(new WorkoutSession(), input);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody WorkoutSessionDto input,
            @RequestHeader("X-Previous-Operation") UUID expected) {
        var original = access.forUpdate(WorkoutSession.class, id, input, expected);
        if (original.getOperationId().equals(input.getOperationId())) return get(id);
        return write(original, input);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> remove(@PathVariable UUID id, @RequestHeader("X-Previous-Operation") UUID expected) {
        access.checkDelete(WorkoutSession.class, id, expected);
        return super.delete(id);
    }

    private ResponseEntity<?> write(WorkoutSession original, WorkoutSessionDto input) {
        var saved = records.saveWorkout(original, input);
        var errors = validator.validateAll("WorkoutSession", saved);
        if (!errors.isEmpty()) {
            org.springframework.transaction.interceptor.TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return ResponseEntity.badRequest().body(new ValidationErrorResponse(errors));
        }
        return ResponseEntity.ok(super.map(saved, WorkoutSessionDto.class));
    }
}
