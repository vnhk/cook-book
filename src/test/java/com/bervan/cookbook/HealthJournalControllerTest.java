package com.bervan.cookbook;

import com.bervan.common.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HealthJournalControllerTest {
    @Test void isolatesOwnersAndRejectsStaleWrites() throws Exception {
        var db = mock(EntityManager.class);
        var mapper = new ObjectMapper();
        var controller = new HealthJournalController(db, mapper);
        var owner = UUID.randomUUID();
        var journal = new HealthJournal(owner);
        journal.revision = 3L;
        journal.contents = "{\"exercises\":[]}";
        when(db.find(HealthJournal.class, owner)).thenReturn(journal);
        when(db.find(HealthJournal.class, owner, LockModeType.PESSIMISTIC_WRITE)).thenReturn(journal);
        try (var auth = mockStatic(AuthService.class)) {
            auth.when(AuthService::getLoggedUserId).thenReturn(owner);
            var current = controller.read();
            assertEquals(3L, current.revision());
            assertEquals(current, controller.save(new HealthJournalController.Snapshot(2, current.data())));
            var stale = new HealthJournalController.Snapshot(2, mapper.createObjectNode());
            assertEquals(409, assertThrows(ResponseStatusException.class, () -> controller.save(stale)).getStatusCode().value());
            auth.when(AuthService::getLoggedUserId).thenReturn(UUID.randomUUID());
            assertEquals(-1L, controller.read().revision());
        }
    }
}
