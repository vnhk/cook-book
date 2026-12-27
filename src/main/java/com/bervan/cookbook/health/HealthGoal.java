package com.bervan.cookbook.health;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "health_goal",
        uniqueConstraints = @UniqueConstraint(columnNames = {"journal_owner", "client_id"}))
public class HealthGoal extends JournalEntry {
    String direction;
    LocalDate startDate;
    LocalDate targetDate;
    double baselineKg;
    double targetKg;
    Double upperKg;
    String status;
}
