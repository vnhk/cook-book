package com.bervan.cookbook;

import com.bervan.common.service.AuthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/cook-book/journal")
public class HealthJournalController {
    private final EntityManager db;
    private final ObjectMapper mapper;

    public HealthJournalController(EntityManager db, ObjectMapper mapper) {
        this.db = db;
        this.mapper = mapper;
    }

    public record Snapshot(long revision, JsonNode data) {}

    private UUID owner() {
        UUID id = AuthService.getLoggedUserId();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return id;
    }

    @GetMapping
    public Snapshot read() throws IOException {
        HealthJournal journal = db.find(HealthJournal.class, owner());
        return journal == null ? new Snapshot(-1, mapper.createObjectNode())
                : new Snapshot(journal.revision, mapper.readTree(journal.contents));
    }

    @PutMapping
    @Transactional
    public Snapshot save(@RequestBody Snapshot input) {
        UUID id = owner();
        if (input.data == null || !input.data.isObject())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        HealthJournal journal = db.find(HealthJournal.class, id, LockModeType.PESSIMISTIC_WRITE);
        String contents = input.data.toString();
        if (journal != null && contents.equals(journal.contents))
            return new Snapshot(journal.revision, input.data);
        if (input.revision != (journal == null ? -1 : journal.revision))
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        if (journal == null) {
            journal = new HealthJournal(id);
            journal.contents = contents;
            db.persist(journal);
        } else {
            journal.contents = contents;
        }
        db.flush();
        return new Snapshot(journal.revision, input.data);
    }
}
