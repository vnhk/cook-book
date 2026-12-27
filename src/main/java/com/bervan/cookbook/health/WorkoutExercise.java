package com.bervan.cookbook.health;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "health_movement")
public class WorkoutExercise extends HealthRow {
    String movementId;
    @Embedded TrainingTarget target;
    String decision;
    boolean skipped;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "movement_id", nullable = false)
    @OrderColumn(name = "sort_order")
    @BatchSize(size = 64)
    List<WorkoutSet> sets = new ArrayList<>();
}
