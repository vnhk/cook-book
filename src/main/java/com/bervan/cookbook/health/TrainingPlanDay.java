package com.bervan.cookbook.health;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "health_plan_day")
public class TrainingPlanDay extends HealthRow {
    @Column(columnDefinition = "TEXT") String name;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "plan_day_id", nullable = false)
    @OrderColumn(name = "sort_order")
    @BatchSize(size = 64)
    List<TrainingPlanExercise> items = new ArrayList<>();
}
