package com.bervan.cookbook.health;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;

@Entity
@Table(name = "health_session",
        uniqueConstraints = @UniqueConstraint(columnNames = {"journal_owner", "client_id"}),
        indexes = @Index(columnList = "journal_owner, workout_date, ended"))
public class WorkoutSession extends JournalEntry {
    @Column(columnDefinition = "TEXT") String name;
    @Column(columnDefinition = "TEXT") String planName;
    String planId;
    @Column(name = "workout_date", nullable = false) LocalDate date;
    long started;
    long ended;
    long deadline;
    String lastSetId;
    boolean autoRest;
    boolean buzz;
    int currentExercise;
    Double kcal;
    @Column(columnDefinition = "TEXT") String notes;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "session_id", nullable = false)
    @OrderColumn(name = "sort_order")
    @BatchSize(size = 64)
    List<WorkoutExercise> items = new ArrayList<>();
}
