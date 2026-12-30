package com.bervan.cookbook.api;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.controller.BaseOwnedController;
import com.bervan.common.controller.ValidationErrorResponse;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.common.model.BervanOwnedBaseEntity;
import com.bervan.common.service.BaseService;
import com.bervan.cookbook.model.FitnessRecord;
import com.bervan.cookbook.service.FitnessAccess;
import com.bervan.core.model.BaseDTO;
import com.bervan.core.model.BaseModel;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Keep version checks and the corresponding write in one transaction. */
@Transactional
public abstract class FitnessController<T extends BervanOwnedBaseEntity<UUID> & BaseModel<UUID> & FitnessRecord,
        D extends FitnessRecord & BaseDTO<UUID>> extends BaseOwnedController<T, UUID> {
    private final FitnessAccess access;
    private final Class<T> type;
    private final Class<D> dtoType;

    protected FitnessController(BaseService<UUID, T> service, BervanDTOMapper mapper, EntityConfigValidator validator,
                                FitnessAccess access, Class<T> type, Class<D> dtoType) {
        super(service, mapper, validator, type.getSimpleName());
        this.access = access;
        this.type = type;
        this.dtoType = dtoType;
    }

    @GetMapping
    public ResponseEntity<Page<D>> list(@RequestParam MultiValueMap<String, String> filters,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return super.search(filters, page, size, dtoType, type);
    }

    @GetMapping("/{id}")
    public ResponseEntity<D> get(@PathVariable UUID id) {
        return super.getById(id, dtoType);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody D input) {
        if (access.isCreateRetry(type, input)) return get(input.getId());
        return write(null, input);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable UUID id, @RequestBody D input,
                                    @RequestHeader("X-Previous-Operation") UUID expected) {
        T original = access.forUpdate(type, id, input, expected);
        if (original.getOperationId().equals(input.getOperationId())) return get(id);
        return write(original, input);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> remove(@PathVariable UUID id, @RequestHeader("X-Previous-Operation") UUID expected) {
        access.checkDelete(type, id, expected);
        return super.delete(id);
    }

    /** Aggregates override this method to reconcile children on the original instance. */
    protected ResponseEntity<?> write(T original, D input) {
        return original == null ? super.create(input) : super.update(input);
    }

    protected ResponseEntity<?> validateSaved(T saved) {
        var errors = validator.validateAll(type.getSimpleName(), saved);
        if (!errors.isEmpty()) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return ResponseEntity.badRequest().body(new ValidationErrorResponse(errors));
        }
        return ResponseEntity.ok(super.map(saved, dtoType));
    }
}
