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
public class Exercise extends BervanOwnedBaseEntity<UUID> implements BaseModel<UUID>, FitnessRecord {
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
    @Column(columnDefinition = "TEXT")
    private String muscle;
    @Column(columnDefinition = "TEXT")
    private String secondary;
    @Column(columnDefinition = "TEXT")
    private String equipment;
    @Column(columnDefinition = "TEXT")
    private String instructions;
    @Column(columnDefinition = "TEXT")
    private String notes;
    @Enumerated(EnumType.STRING)
    private TrackingMode mode;
    private double restSeconds;
    private boolean favorite;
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
