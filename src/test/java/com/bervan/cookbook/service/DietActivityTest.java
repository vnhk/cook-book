package com.bervan.cookbook.service;

import com.bervan.common.service.AuthService;
import com.bervan.cookbook.WorkoutCredit;
import com.bervan.cookbook.model.DietDay;
import com.bervan.cookbook.repository.DietDayRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DietActivityTest {
    @Test void workoutOnlyDayAndRestDayUseSettingsWithoutCopyingActivity() {
        var owner = UUID.randomUUID();
        var date = LocalDate.of(2026, 12, 1);
        var previous = new DietDay();
        previous.setActivityKcal(600);
        previous.setActivityKcalPercent(75);
        previous.setTargetKcal(2000);
        var repo = mock(DietDayRepository.class);
        when(repo.findFirstByOwners_IdAndDeletedFalseAndTargetKcalIsNotNullAndDateBetweenOrderByDateDesc(
                owner, date.minusDays(31), date.minusDays(1))).thenReturn(Optional.of(previous));
        var diet = new DietService(repo, null, null);
        var workouts = mock(WorkoutCredit.class);
        var dashboard = new DietDashboardService(diet, workouts);
        try (var auth = mockStatic(AuthService.class)) {
            auth.when(AuthService::getLoggedUserId).thenReturn(owner);
            var day = diet.defaults(date);
            assertEquals(date, day.getDate());
            assertNull(day.getActivityKcal());
            assertEquals(0, WorkoutCredit.credit(day, Map.of()));
            when(workouts.totals(date, date)).thenReturn(Map.of(date, 400.0));
            var chart = dashboard.getChartData(date, date, DietDashboardService.GroupBy.DAY);
            assertEquals(List.of(300.0), chart.activityKcal());
            assertEquals(List.of(2300.0), chart.targetKcal());
        }
    }
}
