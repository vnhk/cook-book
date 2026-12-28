package com.bervan.cookbook.model;

import com.bervan.common.model.BervanOwnedBaseEntity;
import com.bervan.core.model.BaseModel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Getter
@Setter
@Inheritance(strategy = InheritanceType.TABLE_PER_CLASS)
public class HealthGoal extends BervanOwnedBaseEntity<UUID> implements BaseModel<UUID>, FitnessRecord {
    @Id
    private UUID id;
    @Version
    private Long version;
    private Boolean deleted = false;
    private LocalDateTime modificationDate;
    @Column(nullable = false)
    private UUID operationId;
    @Enumerated(EnumType.STRING)
    private GoalDirection direction;
    private LocalDate startDate;
    private LocalDate targetDate;
    private double baselineKg;
    private double targetKg;
    private Double upperKg;
    @Enumerated(EnumType.STRING)
    private GoalStatus status;

    @Override
    public Boolean isDeleted() {
        return deleted;
    }

    @PrePersist
    @PreUpdate
    private void touch() {
        modificationDate = LocalDateTime.now();
    }
}
