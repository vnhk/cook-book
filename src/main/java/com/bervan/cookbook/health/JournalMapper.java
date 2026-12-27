package com.bervan.cookbook.health;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.*;

/** Maps the offline wire format to managed rows. Never accepts database keys or owners. */
@Component
class JournalMapper {
    private final ObjectMapper json;

    JournalMapper(ObjectMapper json) {
        this.json = json;
    }

    static void require(boolean valid, String field) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field);
    }

    static String id(JsonNode node) {
        String id = node.path("id").asText("");
        require(!id.isBlank() && id.length() <= 100, "id");
        return id;
    }

    private static LocalDate date(JsonNode node, String key) {
        try {
            return LocalDate.parse(node.path(key).asText());
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + key);
        }
    }

    private static Double optional(JsonNode node, String key) {
        String text = node.path(key).asText("");
        if (text.isBlank()) return null;
        double v = node.path(key).asDouble(Double.NaN);
        require(Double.isFinite(v) && v >= 0, key);
        return v;
    }

    private static double number(JsonNode node, String key) {
        Double value = optional(node, key);
        require(value != null, key);
        return value;
    }

    private static String display(Double value) {
        return value == null ? "" : BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private <T> T decode(JsonNode node, Class<T> type) {
        try {
            return json.convertValue(node, type);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + type.getSimpleName());
        }
    }

    private TrainingTarget target(JsonNode node) {
        id(node.path("x"));
        TrainingTarget t = decode(node, TrainingTarget.class);
        require(t.count() > 0 && t.min() >= 1 && t.max() >= t.min() && t.kg() >= 0
                && t.rest() >= 0 && t.seconds() > 0 && t.increment() >= 0, "exercise target");
        return t;
    }

    // Reuse managed children. New sets do not replace the previous sets or their database keys.
    private static <T> void children(JsonNode input, List<T> rows, Supplier<T> create,
                                     Function<T, String> key, BiConsumer<T, JsonNode> copy) {
        require(input.isArray(), "children");
        Map<String, T> known = new HashMap<>();
        if (key != null) rows.forEach(v -> known.put(key.apply(v), v));
        Set<String> seen = new HashSet<>();
        List<T> ordered = new ArrayList<>();
        for (JsonNode node : input) {
            int index = ordered.size();
            T row;
            if (key == null) row = index < rows.size() ? rows.get(index) : create.get();
            else {
                String id = id(node);
                require(seen.add(id), "duplicate child id");
                row = known.get(id);
                if (row == null) row = create.get();
            }
            copy.accept(row, node);
            ordered.add(row);
        }
        if (!rows.equals(ordered)) {
            rows.clear();
            rows.addAll(ordered);
        }
    }

    void exercise(Exercise row, JsonNode n) {
        row.details = decode(n, ExerciseSnapshot.class);
        require(row.details.name() != null && !row.details.name().isBlank() && row.details.rest() >= 0, "exercise");
    }

    void plan(TrainingPlan p, JsonNode n) {
        p.name = n.path("name").asText();
        p.nextDate = date(n, "date");
        p.nextDay = n.path("index").asInt();
        p.weekly = n.path("weekly").asBoolean();
        p.archived = n.path("archived").asBoolean();
        children(n.path("days"), p.days, TrainingPlanDay::new, null, (d, v) -> {
            d.name = v.path("name").asText();
            children(v.path("items"), d.items, TrainingPlanExercise::new, null,
                    (x, item) -> x.target = target(item));
        });
        require(p.nextDay >= 0 && p.nextDay < p.days.size() && (!p.weekly || p.days.size() <= 7), "plan");
    }

    void session(WorkoutSession w, JsonNode n) {
        w.name = n.path("name").asText();
        w.planName = n.path("planName").asText();
        w.planId = n.path("planId").asText();
        w.date = date(n, "date");
        w.started = n.path("started").asLong();
        w.ended = n.path("ended").asLong();
        w.currentExercise = n.path("index").asInt();
        w.deadline = n.path("deadline").asLong();
        w.lastSetId = n.path("lastSetId").asText("");
        w.buzz = n.path("buzz").asBoolean();
        w.autoRest = n.path("autoRest").asBoolean(true);
        w.kcal = optional(n, "kcal");
        w.notes = n.path("notes").asText();
        children(n.path("items"), w.items, WorkoutExercise::new, a -> a.movementId, (a, v) -> {
            a.movementId = id(v);
            a.target = target(v);
            a.skipped = v.path("skipped").asBoolean();
            a.decision = v.path("decision").asText();
            children(v.path("sets"), a.sets, WorkoutSet::new, r -> r.setId, this::set);
        });
        require(w.currentExercise >= 0 && w.currentExercise < Math.max(1, w.items.size()), "exercise index");
    }

    private void set(WorkoutSet r, JsonNode n) {
        r.setId = id(n);
        r.kg = number(n, "kg");
        r.reps = n.path("reps").asInt();
        r.seconds = number(n, "seconds");
        r.effort = n.path("effort").asText();
        r.kind = n.path("kind").asText(null);
        r.km = optional(n, "km");
        r.route = n.path("route").asText(null);
    }

    void check(HealthCheckIn c, JsonNode n) {
        c.checkDate = date(n, "id");
        c.sleepHours = optional(n, "sleep");
        c.energy = optional(n, "energy");
        c.soreness = optional(n, "soreness");
        c.waistCm = optional(n, "waist");
        require((c.sleepHours == null || c.sleepHours <= 24) && (c.energy == null || c.energy <= 10)
                && (c.soreness == null || c.soreness <= 10), "daily check");
        c.notes = n.path("notes").asText();
        children(n.path("measurements"), c.measurements, BodyMeasurement::new, null, (m, v) -> {
            m.name = v.path("name").asText();
            m.cm = number(v, "cm");
            require(!m.name.isBlank() && m.cm > 0, "measurement");
        });
    }

    void goal(HealthGoal g, JsonNode n) {
        g.startDate = date(n, "start");
        g.targetDate = n.path("end").asText("").isEmpty() ? null : date(n, "end");
        g.baselineKg = number(n, "base");
        g.targetKg = number(n, "target");
        g.upperKg = optional(n, "upper");
        g.status = n.path("status").asText();
        g.direction = n.path("direction").asText();
        require(Set.of("Active", "Paused", "Completed").contains(g.status)
                && (g.targetDate == null || !g.targetDate.isBefore(g.startDate))
                && g.baselineKg > 0 && g.targetKg > 0 && switch (g.direction) {
                    case "Lose weight" -> g.targetKg < g.baselineKg;
                    case "Gain weight" -> g.targetKg > g.baselineKg;
                    case "Maintain weight" -> g.upperKg != null && g.upperKg >= g.targetKg;
                    default -> false;
                }, "goal");
    }

    ObjectNode plan(TrainingPlan p) {
        ObjectNode out = json.createObjectNode().put("id", p.clientId).put("name", p.name)
                .put("date", p.nextDate.toString()).put("index", p.nextDay)
                .put("weekly", p.weekly).put("archived", p.archived);
        var days = out.putArray("days");
        for (var d : p.days) {
            var items = days.addObject().put("name", d.name).putArray("items");
            d.items.forEach(t -> items.add((JsonNode) json.valueToTree(t.target)));
        }
        return out;
    }

    ObjectNode session(WorkoutSession w) {
        ObjectNode out = json.createObjectNode().put("id", w.clientId).put("name", w.name)
                .put("planName", w.planName).put("planId", w.planId).put("date", w.date.toString())
                .put("started", w.started).put("ended", w.ended).put("index", w.currentExercise)
                .put("deadline", w.deadline).put("lastSetId", w.lastSetId)
                .put("autoRest", w.autoRest).put("buzz", w.buzz)
                .put("kcal", display(w.kcal)).put("notes", w.notes);
        var items = out.putArray("items");
        for (var a : w.items) {
            ObjectNode item = json.valueToTree(a.target);
            item.put("id", a.movementId).put("decision", a.decision).put("skipped", a.skipped);
            var sets = item.putArray("sets");
            for (var r : a.sets) {
                var set = sets.addObject().put("id", r.setId).put("kg", r.kg).put("reps", r.reps)
                        .put("seconds", r.seconds).put("effort", r.effort);
                if (r.kind != null) set.put("kind", r.kind);
                if (r.km != null) set.put("km", r.km);
                if (r.route != null) set.put("route", r.route);
            }
            items.add(item);
        }
        return out;
    }

    ObjectNode check(HealthCheckIn c) {
        ObjectNode out = json.createObjectNode().put("id", c.clientId).put("sleep", display(c.sleepHours))
                .put("energy", display(c.energy)).put("soreness", display(c.soreness))
                .put("waist", display(c.waistCm)).put("notes", c.notes);
        var measures = out.putArray("measurements");
        c.measurements.forEach(m -> measures.addObject().put("name", m.name).put("cm", display(m.cm)));
        return out;
    }

    ObjectNode goal(HealthGoal g) {
        return json.createObjectNode().put("id", g.clientId).put("direction", g.direction)
                .put("start", g.startDate.toString()).put("end", Objects.toString(g.targetDate, ""))
                .put("base", display(g.baselineKg)).put("target", display(g.targetKg))
                .put("upper", display(g.upperKg)).put("status", g.status);
    }
}
