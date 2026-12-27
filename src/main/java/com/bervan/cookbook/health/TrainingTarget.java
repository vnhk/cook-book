package com.bervan.cookbook.health;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

@Embeddable
@JsonIgnoreProperties(ignoreUnknown = true)
public record TrainingTarget(
        @Embedded ExerciseSnapshot x,
        @Column(name = "load_step") double increment,
        @Column(name = "effort_limit") String limit,
        @Column(name = "superset_group", columnDefinition = "TEXT") String group,
        @Column(name = "target_sets") int count,
        @Column(name = "min_reps") double min,
        @Column(name = "max_reps") double max,
        @Column(name = "target_kg") double kg,
        @Column(name = "target_seconds") double seconds,
        @Column(name = "rest_seconds") double rest,
        @Column(columnDefinition = "TEXT") String notes) {}
