package com.bervan.cookbook.health;

import com.bervan.common.service.AuthService;
import com.bervan.cookbook.service.DietService;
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

    private final DietService diet;

    JournalService(JournalRepository store, JournalMapper mapper, ObjectMapper json, DietService diet) {
        this.diet = diet;
        this.store = store;
        this.mapper = mapper;
        this.json = json;
    }

    private UUID owner() {
        UUID owner = AuthService.getLoggedUserId();
        if (owner == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return owner;
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, Double> totals(LocalDate from, LocalDate to) {
        return store.totals(owner(), from, to);
    }

    public Snapshot read() {
        var journal = store.read(owner());
        if (journal == null) return new Snapshot(-1, json.createObjectNode());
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
        return new Snapshot(journal.revision, data);
    }

    public Receipt change(Change input) {
        require(input.operation != null, "operation");
        UUID owner = owner();
        var journal = store.lock(owner);
        if (journal == null) {
            journal = new HealthJournal(owner);
            store.insert(journal);
        }
        if (!input.operation.equals(journal.lastOperation)) {
            if (input.revision != journal.revision) throw new ResponseStatusException(HttpStatus.CONFLICT);
            apply(journal, input.changes);
            journal.lastOperation = input.operation;
            journal.revision++;
        }
        return new Receipt(journal.revision, journal.lastOperation);
    }

    private void apply(HealthJournal journal, JsonNode data) {
        require(data != null && data.isObject(), "journal");
        if (data.has("activePlan")) journal.activePlan = data.path("activePlan").asText("");
        write(journal, data.path("exercises"), Exercise.class, Exercise::new, mapper::exercise);
        write(journal, data.path("plans"), TrainingPlan.class, TrainingPlan::new, mapper::plan);
        write(journal, data.path("checks"), HealthCheckIn.class, HealthCheckIn::new, mapper::check);
        write(journal, data.path("goals"), HealthGoal.class, HealthGoal::new, mapper::goal);
        if (data.has("goals")) require(store.activeGoals(journal) <= 1, "multiple active goals");

        if (data.has("draft") || data.has("sessions") || data.has("deletedSessions")) {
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
            if (data.has("draft")) {
                var old = store.draft(journal);
                if (old != null && !completed.contains(old.clientId)
                        && !old.clientId.equals(draft.path("id").asText())) store.remove(old);
            }
            Set<LocalDate> changedDates = new HashSet<>();
            Set<String> deleted = new HashSet<>();
            for (var key : data.path("deletedSessions")) {
                require(key.isTextual() && !completed.contains(key.textValue()), "deleted session");
                deleted.add(key.textValue());
            }
            for (var row : store.rows(journal, WorkoutSession.class, deleted)) {
                if (row.ended > 0) {
                    changedDates.add(row.date);
                    store.remove(row);
                }
            }
            write(journal, sessions, WorkoutSession.class, WorkoutSession::new, (row, node) -> {
                LocalDate previous = row.ended > 0 ? row.date : null;
                Double kcal = row.kcal;
                mapper.session(row, node);
                LocalDate next = row.ended > 0 ? row.date : null;
                if (!Objects.equals(previous, next) || !Objects.equals(kcal, row.kcal)) {
                    if (previous != null) changedDates.add(previous);
                    if (next != null) changedDates.add(next);
                }
            });
            if (!changedDates.isEmpty()) diet.markActivityChanges(changedDates);
        }
    }

    private <T extends JournalEntry> void write(HealthJournal journal, JsonNode input, Class<T> type,
                                                 Supplier<T> create, BiConsumer<T, JsonNode> copy) {
        if (input.isMissingNode()) return;
        require(input.isArray(), type.getSimpleName());
        Set<String> ids = new HashSet<>();
        for (var node : input) require(ids.add(id(node)), "duplicate entry");
        Map<String, T> existing = new HashMap<>();
        for (T row : store.rows(journal, type, ids)) existing.put(row.clientId, row);
        for (var node : input) {
            var row = existing.get(id(node));
            if (row == null) {
                row = create.get();
                row.journal = journal;
                row.clientId = id(node);
                copy.accept(row, node);
                store.insert(row);
            } else copy.accept(row, node);
        }
    }
}
