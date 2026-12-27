package com.bervan.cookbook;

import jakarta.persistence.*;
import java.util.UUID;

/** Private, versioned user document. Never bind owner or version from a request. */
@Entity
class HealthJournal {
    @Id UUID owner;
    @Version Long revision;
    @Column(columnDefinition = "LONGTEXT", nullable = false)
    String contents;

    protected HealthJournal() {}

    HealthJournal(UUID owner) {
        this.owner = owner;
    }
}
