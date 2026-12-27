package com.bervan.cookbook.health;

import jakarta.persistence.*;
import java.util.UUID;

@MappedSuperclass
abstract class HealthRow {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    UUID rowId;
}
