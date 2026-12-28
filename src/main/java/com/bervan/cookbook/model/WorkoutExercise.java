package com.bervan.cookbook.model;

import com.bervan.common.model.BervanOwnedBaseEntity;
import com.bervan.core.model.BaseModel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@Inheritance(strategy = InheritanceType.TABLE_PER_CLASS)
public class WorkoutExercise extends BervanOwnedBaseEntity<UUID> implements BaseModel<UUID> {
    @Id
    private UUID id;
    @Version
    private Long version;
    private Boolean deleted = false;
    private LocalDateTime modificationDate;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false, updatable = false)
    private WorkoutSession session;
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
    @Column(columnDefinition = "TEXT")
    private String exerciseName;
    @Column(columnDefinition = "TEXT")
    private String muscle;
    @Column(columnDefinition = "TEXT")
    private String secondary;
    @Column(columnDefinition = "TEXT")
    private String equipment;
    @Column(columnDefinition = "TEXT")
    private String instructions;
    @Column(columnDefinition = "TEXT")
    private String cues;
    @Enumerated(EnumType.STRING)
    private TrackingMode mode;
    @Enumerated(EnumType.STRING)
    private ProgressionDecision decision;
    private boolean skipped;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private Exercise exercise;

    @OneToMany(mappedBy = "movement", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @SQLRestriction("deleted = false")
    @OrderBy("position ASC")
    @BatchSize(size = 64)
    private List<WorkoutSet> sets = new ArrayList<>();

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
