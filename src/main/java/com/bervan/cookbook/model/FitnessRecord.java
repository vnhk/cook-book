package com.bervan.cookbook.model;

import java.util.UUID;

/** Identity shared by an offline-editable entity and its request DTO. */
public interface FitnessRecord {
    UUID getId();
    void setId(UUID id);
    UUID getOperationId();
    void setOperationId(UUID operationId);
}
