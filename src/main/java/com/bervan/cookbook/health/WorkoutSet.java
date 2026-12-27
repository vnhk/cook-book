package com.bervan.cookbook.health;

import jakarta.persistence.*;

@Entity
@Table(name = "health_work_set")
public class WorkoutSet extends HealthRow {
    String setId;
    double kg;
    int reps;
    double seconds;
    Double km;
    @Column(columnDefinition = "TEXT") String route;
    String kind;
    String effort;
}
