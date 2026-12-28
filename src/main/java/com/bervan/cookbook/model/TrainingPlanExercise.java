package com.bervan.cookbook.model;

import com.bervan.common.model.BervanOwnedBaseEntity;
import com.bervan.core.model.BaseModel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@Inheritance(strategy = InheritanceType.TABLE_PER_CLASS)
public class TrainingPlanExercise extends BervanOwnedBaseEntity<UUID> implements BaseModel<UUID> {
    @Id
    private UUID id;
    @Version
    private Long version;
    private Boolean deleted = false;
    private LocalDateTime modificationDate;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false, updatable = false)
    private TrainingPlanDay day;
    @Column(name = "sort_order")
    private int position;
    private int targetSets;
    private int minReps;
    private int maxReps;
    private double targetKg;
    private double targetSeconds;
    private double restSeconds;
    @Column(columnDefinition = "TEXT")
    private String notes;
    @Column(columnDefinition = "TEXT")
    private String supersetGroup;
    private double loadStep;
    @Enumerated(EnumType.STRING)
    private Effort effortLimit;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private Exercise exercise;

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
