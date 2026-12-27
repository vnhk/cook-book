package com.bervan.cookbook.health;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

/** Preserve the name, cues, mode and equipment as they were when training started. */
@Embeddable
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExerciseSnapshot(
        @Column(name = "exercise_key", length = 100) String id,
        @Column(name = "exercise_name", columnDefinition = "TEXT") String name,
        @Column(columnDefinition = "TEXT") String muscle,
        @Column(columnDefinition = "TEXT") String equipment,
        @Column(name = "tracking_mode") String mode,
        @Column(name = "secondary_muscle", columnDefinition = "TEXT") String secondary,
        @Column(columnDefinition = "TEXT") String instructions,
        @Column(name = "cues", columnDefinition = "TEXT") String notes,
        @Column(name = "default_rest") double rest,
        boolean favorite, boolean archived) {}
