package com.bervan.cookbook.health;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;

@Entity
@Table(name = "health_plan",
        uniqueConstraints = @UniqueConstraint(columnNames = {"journal_owner", "client_id"}))
public class TrainingPlan extends JournalEntry {
    @Column(columnDefinition = "TEXT") String name;
    int nextDay;
    LocalDate nextDate;
    boolean weekly;
    boolean archived;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "plan_id", nullable = false)
    @OrderColumn(name = "sort_order")
    @BatchSize(size = 64)
    List<TrainingPlanDay> days = new ArrayList<>();
}
