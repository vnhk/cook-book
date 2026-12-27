package com.bervan.cookbook.health;

import jakarta.persistence.*;

/** Only roots have an account. Child rows are accessible exclusively through their parent. */
@MappedSuperclass
abstract class JournalEntry extends HealthRow {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_owner", updatable = false)
    HealthJournal journal;

    @Column(name = "client_id", nullable = false, updatable = false, length = 100)
    String clientId;
}
