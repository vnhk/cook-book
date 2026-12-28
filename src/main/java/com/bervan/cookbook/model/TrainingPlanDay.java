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
public class TrainingPlanDay extends BervanOwnedBaseEntity<UUID> implements BaseModel<UUID> {
    @Id
    private UUID id;
    @Version
    private Long version;
    private Boolean deleted = false;
    private LocalDateTime modificationDate;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false, updatable = false)
    private TrainingPlan plan;
    @Column(name = "sort_order")
    private int position;
    @Column(columnDefinition = "TEXT")
    private String name;

    @OneToMany(mappedBy = "day", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @SQLRestriction("deleted = false")
    @OrderBy("position ASC")
    @BatchSize(size = 64)
    private List<TrainingPlanExercise> items = new ArrayList<>();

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
