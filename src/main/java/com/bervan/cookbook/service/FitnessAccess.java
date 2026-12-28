package com.bervan.cookbook.service;

import com.bervan.common.model.BervanOwnedBaseEntity;
import com.bervan.common.service.AuthService;
import com.bervan.common.user.User;
import com.bervan.cookbook.model.FitnessRecord;
import com.bervan.core.model.BaseDTO;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.function.*;

@Component
public class FitnessAccess {
    private final EntityManager db;

    public FitnessAccess(EntityManager db) {
        this.db = db;
    }

    // Serialize writes that check account-wide invariants, including the first plan or draft.
    public void lockOwner() {
        db.find(User.class, AuthService.getLoggedUserId(), LockModeType.PESSIMISTIC_WRITE);
    }

    public <T extends BervanOwnedBaseEntity<UUID> & FitnessRecord> boolean isCreateRetry(
            Class<T> type, FitnessRecord input) {
        if (input.getId() == null) input.setId(UUID.randomUUID());
        if (input.getOperationId() == null) input.setOperationId(UUID.randomUUID());
        var existing = existing(type, input.getId());
        if (existing.isEmpty()) return false;
        conflict(!input.getOperationId().equals(existing.get().getOperationId()));
        return true;
    }

    public <T extends BervanOwnedBaseEntity<UUID> & FitnessRecord> T forUpdate(
            Class<T> type, UUID id, FitnessRecord input, UUID expected) {
        input.setId(id);
        if (input.getOperationId() == null) input.setOperationId(UUID.randomUUID());
        var original = existing(type, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        conflict(!original.getOperationId().equals(input.getOperationId()) && !original.getOperationId().equals(expected));
        return original;
    }

    public <T extends BervanOwnedBaseEntity<UUID> & FitnessRecord> void checkDelete(
            Class<T> type, UUID id, UUID expected) {
        var original = existing(type, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        conflict(!original.getOperationId().equals(expected));
    }

    private <T extends BervanOwnedBaseEntity<UUID>> Optional<T> existing(Class<T> type, UUID id) {
        lockOwner();
        T entity = db.find(type, id);
        if (entity == null) return Optional.empty();
        if (entity.isDeleted() || !entity.hasAccess(AuthService.getLoggedUserId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return Optional.of(entity);
    }

    public static void require(boolean valid, String field) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field);
    }

    public static void conflict(boolean condition) {
        if (condition) throw new ResponseStatusException(HttpStatus.CONFLICT, "This record has changed");
    }

    public static boolean validNumber(double value) {
        return Double.isFinite(value) && value >= 0;
    }

    // The parent owns the collection. Never accept a child UUID belonging to another parent.
    <T extends BervanOwnedBaseEntity<UUID>, D extends BaseDTO<UUID>> void reconcile(
            List<T> rows, List<D> input, Class<T> type, Supplier<T> create, ObjIntConsumer<T> position,
            BiConsumer<T, D> apply, Consumer<T> remove) {
        require(input != null, "children");
        Map<UUID, T> known = new HashMap<>();
        rows.forEach(row -> known.put(row.getId(), row));
        List<T> ordered = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (D dto : input) {
            require(dto != null && dto.getId() != null && seen.add(dto.getId()), "child ID");
            T row = known.remove(dto.getId());
            if (row == null) {
                conflict(db.find(type, dto.getId()) != null);
                row = create.get();
                row.setId(dto.getId());
                row.addOwner(db.getReference(User.class, AuthService.getLoggedUserId()));
            }
            position.accept(row, ordered.size());
            apply.accept(row, dto);
            ordered.add(row);
        }
        known.values().forEach(remove);
        rows.clear();
        rows.addAll(ordered);
    }
}
