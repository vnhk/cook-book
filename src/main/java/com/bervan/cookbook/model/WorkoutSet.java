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
public class WorkoutSet extends BervanOwnedBaseEntity<UUID> implements BaseModel<UUID> {
    @Id
    private UUID id;
    @Version
    private Long version;
    private Boolean deleted = false;
    private LocalDateTime modificationDate;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false, updatable = false)
    private WorkoutExercise movement;
    @Column(name = "sort_order")
    private int position;
    private double kg;
    private int reps;
    private double seconds;
    private Double km;
    @Column(columnDefinition = "TEXT")
    private String route;
    @Enumerated(EnumType.STRING)
    private SetKind kind;
    @Enumerated(EnumType.STRING)
    private Effort effort;
    private boolean lastRecorded;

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
