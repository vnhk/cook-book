package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.controller.BaseOwnedController;
import com.bervan.common.controller.ValidationErrorResponse;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.model.HealthCheckIn;
import com.bervan.cookbook.service.HealthCheckInService;
import com.bervan.cookbook.service.FitnessAccess;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@Transactional
@RequestMapping("/api/cook-book/health-check-ins")
public class HealthCheckInRestController extends BaseOwnedController<HealthCheckIn, UUID> {
    private final FitnessAccess access;
    private final HealthCheckInService records;

    public HealthCheckInRestController(HealthCheckInService service, BervanDTOMapper mapper,
                                EntityConfigValidator validator, FitnessAccess access) {
        super(service, mapper, validator, "HealthCheckIn");
        this.access = access;
        this.records = service;
    }

    @GetMapping
    public ResponseEntity<Page<HealthCheckInDto>> list(@RequestParam MultiValueMap<String, String> filters,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return super.search(filters, page, size, HealthCheckInDto.class, HealthCheckIn.class);
    }

    @GetMapping("/{id}")
    public ResponseEntity<HealthCheckInDto> get(@PathVariable UUID id) {
        return super.getById(id, HealthCheckInDto.class);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody HealthCheckInDto input) {
        if (access.isCreateRetry(HealthCheckIn.class, input)) return get(input.getId());
        return write(new HealthCheckIn(), input);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody HealthCheckInDto input,
            @RequestHeader("X-Previous-Operation") UUID expected) {
        var original = access.forUpdate(HealthCheckIn.class, id, input, expected);
        if (original.getOperationId().equals(input.getOperationId())) return get(id);
        return write(original, input);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> remove(@PathVariable UUID id, @RequestHeader("X-Previous-Operation") UUID expected) {
        access.checkDelete(HealthCheckIn.class, id, expected);
        return super.delete(id);
    }

    private ResponseEntity<?> write(HealthCheckIn original, HealthCheckInDto input) {
        var saved = records.saveCheck(original, input);
        var errors = validator.validateAll("HealthCheckIn", saved);
        if (!errors.isEmpty()) {
            org.springframework.transaction.interceptor.TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return ResponseEntity.badRequest().body(new ValidationErrorResponse(errors));
        }
        return ResponseEntity.ok(super.map(saved, HealthCheckInDto.class));
    }
}
