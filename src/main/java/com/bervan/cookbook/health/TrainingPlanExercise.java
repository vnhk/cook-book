package com.bervan.cookbook.health;

import jakarta.persistence.*;

@Entity
@Table(name = "health_plan_exercise")
public class TrainingPlanExercise extends HealthRow {
    @Embedded TrainingTarget target;
}
