package com.bervan.cookbook;

import com.bervan.cookbook.health.JournalService;
import com.bervan.cookbook.model.DietDay;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;

@Service
public class WorkoutCredit {
    private final JournalService journal;

    public WorkoutCredit(JournalService journal) {
        this.journal = journal;
    }

    public Map<LocalDate, Double> totals(LocalDate from, LocalDate to) {
        return journal.totals(from, to);
    }

    public static double credit(DietDay day, Map<LocalDate, Double> totals) {
        double workouts = totals.getOrDefault(day.getDate(), 0.0);
        Integer manual = day.getActivityKcal();
        double selected = manual == null || "Workouts".equals(day.getActivitySource()) ? workouts :
                "Separate".equals(day.getActivitySource()) ? manual + workouts : manual;
        return selected * Objects.requireNonNullElse(day.getActivityKcalPercent(), 100) / 100.0;
    }
}
