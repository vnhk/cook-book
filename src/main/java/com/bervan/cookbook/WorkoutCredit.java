package com.bervan.cookbook;

import com.bervan.common.service.AuthService;
import com.bervan.cookbook.model.DietDay;
import com.bervan.cookbook.repository.WorkoutSessionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Service
public class WorkoutCredit {
    private final WorkoutSessionRepository workouts;

    public WorkoutCredit(WorkoutSessionRepository workouts) {
        this.workouts = workouts;
    }

    public Map<LocalDate, Double> totals(LocalDate from, LocalDate to) {
        var result = new HashMap<LocalDate, Double>();
        workouts.totals(AuthService.getLoggedUserId(), from, to)
                .forEach(row -> result.put(row.getDate(), row.getKcal()));
        return result;
    }

    public static double credit(DietDay day, Map<LocalDate, Double> totals) {
        double workouts = totals.getOrDefault(day.getDate(), 0.0);
        Integer manual = day.getActivityKcal();
        double selected = manual == null || "Workouts".equals(day.getActivitySource()) ? workouts :
                "Separate".equals(day.getActivitySource()) ? manual + workouts : manual;
        return selected * Objects.requireNonNullElse(day.getActivityKcalPercent(), 100) / 100.0;
    }
}
