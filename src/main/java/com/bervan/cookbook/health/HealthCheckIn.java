package com.bervan.cookbook.health;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;

@Entity
@Table(name = "health_check_in",
        uniqueConstraints = @UniqueConstraint(columnNames = {"journal_owner", "client_id"}))
public class HealthCheckIn extends JournalEntry {
    LocalDate checkDate;
    Double sleepHours;
    Double energy;
    Double soreness;
    Double waistCm;
    @Column(columnDefinition = "TEXT") String notes;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "check_in_id", nullable = false)
    @OrderColumn(name = "sort_order")
    @BatchSize(size = 64)
    List<BodyMeasurement> measurements = new ArrayList<>();
}
