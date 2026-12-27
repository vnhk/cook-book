package com.bervan.cookbook.health;

import jakarta.persistence.*;

@Entity
@Table(name = "health_measurement")
public class BodyMeasurement extends HealthRow {
    @Column(columnDefinition = "TEXT") String name;
    double cm;
}
