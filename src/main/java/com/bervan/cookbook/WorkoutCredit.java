package com.bervan.cookbook;

import com.bervan.common.service.AuthService;
import com.bervan.cookbook.model.DietDay;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.*;

@Service
public class WorkoutCredit {
    private final EntityManager db;
    private final ObjectMapper mapper;

    public WorkoutCredit(EntityManager db, ObjectMapper mapper) {
        this.db = db;
        this.mapper = mapper;
    }

    public Map<LocalDate, Double> totals() {
        var journal = db.find(HealthJournal.class, AuthService.getLoggedUserId());
        if (journal == null) return Map.of();
        try {
            return sum(mapper.readTree(journal.contents).path("sessions"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Map<LocalDate, Double> sum(JsonNode sessions) {
        Map<LocalDate, Double> values = new HashMap<>();
        Set<String> counted = new HashSet<>();
        for (var session : sessions) {
            if (session.path("ended").asLong() <= 0 || !counted.add(session.path("id").asText())) continue;
            try {
                double kcal = session.path("kcal").asDouble();
                if (Double.isFinite(kcal) && kcal >= 0)
                    values.merge(LocalDate.parse(session.path("date").asText()), kcal, Double::sum);
            } catch (java.time.format.DateTimeParseException ignored) {
                // Incomplete imported sessions have no usable day.
            }
        }
        return values;
    }

    public static double credit(DietDay day, Map<LocalDate, Double> totals) {
        double workouts = totals.getOrDefault(day.getDate(), 0.0);
        Integer manual = day.getActivityKcal();
        double selected = manual == null || "Workouts".equals(day.getActivitySource()) ? workouts :
                "Separate".equals(day.getActivitySource()) ? manual + workouts : manual;
        return selected * Objects.requireNonNullElse(day.getActivityKcalPercent(), 100) / 100.0;
    }
}
