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
public class PerformanceGoal extends BervanOwnedBaseEntity<UUID> implements BaseModel<UUID>, FitnessRecord {
    public enum Metric {
        INCREASE, DECREASE, LOAD, ASSISTANCE, REPS, DURATION, DISTANCE,
        WORKOUTS, TOTAL_DISTANCE, TOTAL_DURATION, TOTAL_REPS,
        WORKOUT_TIME, SPEED, PACE, TRAINING_DAYS
    }

    public enum Interval { WEEK, MONTH, YEAR }

    @Id
    private UUID id;
    @Version
    private Long version;
    private Boolean deleted = false;
    private LocalDateTime modificationDate;
    @Column(nullable = false)
    private UUID operationId;
    @Enumerated(EnumType.STRING)
    private Metric metric;
    @Enumerated(EnumType.STRING)
    private Interval cadence;
    private UUID exerciseId;
    @Column(columnDefinition = "TEXT")
    private String measurement;
    private LocalDate startDate;
    private LocalDate targetDate;
    private double targetValue;
    private Integer repetitions;
    private Integer maxSeconds;
    private boolean archived;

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
