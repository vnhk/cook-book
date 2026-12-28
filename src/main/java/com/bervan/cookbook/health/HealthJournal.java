package com.bervan.cookbook.health;

import jakarta.persistence.*;
import java.util.UUID;

/** Per-account sync state. Each accepted operation advances the revision under a write lock. */
@Entity
public class HealthJournal {
    @Id UUID owner;
    long revision = -1;
    UUID lastOperation;
    String activePlan;

    protected HealthJournal() {}

    HealthJournal(UUID owner) {
        this.owner = owner;
    }
}
