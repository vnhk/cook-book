package com.bervan.cookbook.health;

import jakarta.persistence.*;
import java.util.UUID;

/** One lock and sync cursor per account. Existing contents are an immutable migration backup. */
@Entity
public class HealthJournal {
    @Id UUID owner;
    @Version Long revision;
    @Column(columnDefinition = "LONGTEXT", nullable = false, updatable = false)
    String contents = "{}";
    Long syncRevision;
    UUID lastOperation;
    String activePlan;

    protected HealthJournal() {}

    HealthJournal(UUID owner) {
        this.owner = owner;
        syncRevision = -1L;
    }
}
