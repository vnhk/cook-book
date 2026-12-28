package com.bervan.cookbook.model;

import com.bervan.common.model.BervanOwnedBaseEntity;
import com.bervan.core.model.BaseModel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@Inheritance(strategy = InheritanceType.TABLE_PER_CLASS)
public class TrainingPlan extends BervanOwnedBaseEntity<UUID> implements BaseModel<UUID>, FitnessRecord {
    @Id
    private UUID id;
    @Version
    private Long version;
    private Boolean deleted = false;
    private LocalDateTime modificationDate;
    @Column(nullable = false)
    private UUID operationId;
    @Column(columnDefinition = "TEXT")
    private String name;
    private int nextDay;
    private LocalDate nextDate;
    private boolean weekly;
    private boolean archived;
    private boolean active;

    @OneToMany(mappedBy = "plan", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @SQLRestriction("deleted = false")
    @OrderBy("position ASC")
    @BatchSize(size = 64)
    private List<TrainingPlanDay> days = new ArrayList<>();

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
