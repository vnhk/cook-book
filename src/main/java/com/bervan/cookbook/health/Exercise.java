package com.bervan.cookbook.health;

import jakarta.persistence.*;

@Entity
@Table(name = "health_exercise",
        uniqueConstraints = @UniqueConstraint(columnNames = {"journal_owner", "client_id"}))
public class Exercise extends JournalEntry {
    @Embedded ExerciseSnapshot details;
}
