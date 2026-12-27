package com.bervan.cookbook.health;

import com.bervan.common.service.AuthService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;
import java.util.function.*;

import static com.bervan.cookbook.health.JournalMapper.*;

@Service
@Transactional
public class JournalService {
    public record Snapshot(long revision, JsonNode data) {}
    public record Change(long revision, UUID operation, JsonNode changes) {}
    public record Receipt(long revision, UUID operation) {}

    private final JournalRepository store;
    private final JournalMapper mapper;
    private final ObjectMapper json;

    JournalService(JournalRepository store, JournalMapper mapper, ObjectMapper json) {
        this.store = store;
        this.mapper = mapper;
        this.json = json;
    }

    private HealthJournal open(boolean create) {
        UUID owner = AuthService.getLoggedUserId();
        if (owner == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var journal = store.lock(owner);
        if (journal == null) {
            if (!create) return null;
            journal = new HealthJournal(owner);
            store.insert(journal);
        } else if (journal.syncRevision == null) {
            // Conversion and cursor update commit together. Retain the pre-migration version for offline clients.
            try {
                journal.syncRevision = journal.revision;
                apply(journal, json.readTree(journal.contents), false);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Cannot migrate health journal", e);
            }
        }
        return journal;
    }

    public Map<LocalDate, Double> totals(LocalDate from, LocalDate to) {
        var journal = open(false);
        return journal == null ? Map.of() : store.totals(journal, from, to);
    }

    public Snapshot read() {
        var journal = open(false);
        return journal == null ? new Snapshot(-1, json.createObjectNode()) : snapshot(journal);
    }

    private Snapshot snapshot(HealthJournal journal) {
        var data = json.createObjectNode().put("activePlan", Objects.toString(journal.activePlan, ""));
        var exercises = data.putArray("exercises");
        store.rows(journal, Exercise.class, null).forEach(e -> exercises.add((JsonNode) json.valueToTree(e.details)));
        var plans = data.putArray("plans");
        store.rows(journal, TrainingPlan.class, null).forEach(p -> plans.add(mapper.plan(p)));
        var sessions = data.putArray("sessions");
        data.putNull("draft");
        for (var session : store.rows(journal, WorkoutSession.class, null)) {
            if (session.ended == 0) data.set("draft", mapper.session(session));
            else sessions.add(mapper.session(session));
        }
        var goals = data.putArray("goals");
        store.rows(journal, HealthGoal.class, null).forEach(g -> goals.add(mapper.goal(g)));
        var checks = data.putArray("checks");
        store.rows(journal, HealthCheckIn.class, null).forEach(c -> checks.add(mapper.check(c)));
        return new Snapshot(journal.syncRevision, data);
    }

    // Compatibility for previously cached app shells.
    public Snapshot replace(Snapshot input) {
        var journal = open(true);
        checkRevision(journal, input.revision);
        apply(journal, input.data, true);
        journal.lastOperation = null;
        journal.syncRevision++;
        return snapshot(journal);
    }

    public Receipt change(Change input) {
        require(input.operation != null, "operation");
        var journal = open(true);
        if (!input.operation.equals(journal.lastOperation)) {
            checkRevision(journal, input.revision);
            apply(journal, input.changes, false);
            journal.lastOperation = input.operation;
            journal.syncRevision++;
        }
        return new Receipt(journal.syncRevision, journal.lastOperation);
    }

    private void checkRevision(HealthJournal journal, long revision) {
        if (revision != journal.syncRevision) throw new ResponseStatusException(HttpStatus.CONFLICT);
    }

    private void apply(HealthJournal journal, JsonNode data, boolean replace) {
        require(data != null && data.isObject(), "journal");
        if (data.has("activePlan") || replace) journal.activePlan = data.path("activePlan").asText("");
        write(journal, data.path("exercises"), Exercise.class, Exercise::new, mapper::exercise, replace);
        write(journal, data.path("plans"), TrainingPlan.class, TrainingPlan::new, mapper::plan, replace);
        write(journal, data.path("checks"), HealthCheckIn.class, HealthCheckIn::new, mapper::check, replace);
        write(journal, data.path("goals"), HealthGoal.class, HealthGoal::new, mapper::goal, replace);
        if (data.has("goals")) require(store.activeGoals(journal) <= 1, "multiple active goals");

        if (data.has("draft") || data.has("sessions") || data.has("deletedSessions") || replace) {
            var sessions = json.createArrayNode();
            Set<String> completed = new HashSet<>();
            require(!data.has("sessions") || data.path("sessions").isArray(), "sessions");
            for (var n : data.path("sessions")) {
                require(n.path("ended").asLong() > 0, "completed workout");
                completed.add(id(n));
                sessions.add(n);
            }
            JsonNode draft = data.path("draft");
            if (data.hasNonNull("draft")) {
                require(draft.path("ended").asLong() == 0, "active workout");
                sessions.add(draft);
            }
            if (!replace && data.has("draft")) {
                var old = store.draft(journal);
                if (old != null && !completed.contains(old.clientId)
                        && !old.clientId.equals(draft.path("id").asText())) store.remove(old);
            }
            Set<String> deleted = new HashSet<>();
            for (var key : data.path("deletedSessions")) {
                require(key.isTextual() && !completed.contains(key.textValue()), "deleted session");
                deleted.add(key.textValue());
            }
            for (var row : store.rows(journal, WorkoutSession.class, deleted)) {
                if (row.ended > 0) store.remove(row);
            }
            write(journal, sessions, WorkoutSession.class, WorkoutSession::new, mapper::session, replace);
        }
    }

    private <T extends JournalEntry> void write(HealthJournal journal, JsonNode input, Class<T> type,
                                                 Supplier<T> create, BiConsumer<T, JsonNode> copy, boolean replace) {
        if (input.isMissingNode() && !replace) return;
        require(input.isMissingNode() || input.isArray(), type.getSimpleName());
        Set<String> ids = new HashSet<>();
        for (var node : input) require(ids.add(id(node)), "duplicate entry");
        Map<String, T> existing = new HashMap<>();
        for (T row : store.rows(journal, type, replace ? null : ids)) existing.put(row.clientId, row);
        for (var node : input) {
            var row = existing.remove(id(node));
            if (row == null) {
                row = create.get();
                row.journal = journal;
                row.clientId = id(node);
                copy.accept(row, node);
                store.insert(row);
            } else copy.accept(row, node);
        }
        if (replace) existing.values().forEach(store::remove);
    }
}
