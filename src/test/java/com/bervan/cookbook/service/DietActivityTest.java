package com.bervan.cookbook.service;

import com.bervan.common.service.AuthService;
import com.bervan.cookbook.WorkoutCredit;
import com.bervan.cookbook.model.DietDay;
import com.bervan.cookbook.repository.DietDayRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import com.bervan.cookbook.service.DietService.ActivityDecision;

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

    @Test void manualWalkCanBeKeptRevisedOrSwitchedWithoutDoubleCounting() {
        var owner = UUID.randomUUID();
        var date = LocalDate.of(2026, 12, 2);
        var day = new DietDay();
        day.setDate(date);
        day.setWeightKg(81.0);
        day.setTargetKcal(2000);
        day.setActivityKcalPercent(75);
        var repo = mock(DietDayRepository.class);
        when(repo.findByOwners_IdAndDeletedFalseAndDateInOrderByDateAsc(owner, Set.of(date))).thenReturn(List.of(day));
        var diet = new DietService(repo, null, null);
        try (var auth = mockStatic(AuthService.class)) {
            auth.when(AuthService::getLoggedUserId).thenReturn(owner);
            diet.updateActivity(new ActivityDecision(date, null, null, null, 153, "Manual"));
            assertEquals(114.75, WorkoutCredit.credit(day, Map.of()));
            var logged = Map.of(date, 180.0);
            diet.markActivityChanges(Set.of(date));
            var first = day.getActivityReviewId();
            assertNotNull(first);
            assertEquals(114.75, WorkoutCredit.credit(day, logged));
            diet.updateActivity(new ActivityDecision(date, first, 153, "Manual", 153, "Manual"));
            assertNull(day.getActivityReviewId());
            diet.markActivityChanges(Set.of(date));
            var second = day.getActivityReviewId();
            assertNotEquals(first, second);
            assertEquals(409, assertThrows(ResponseStatusException.class, () -> diet.updateActivity(
                    new ActivityDecision(date, first, 153, "Manual", null, "Workouts"))).getStatusCode().value());
            diet.updateActivity(new ActivityDecision(date, second, 153, "Manual", 166, "Manual"));
            assertEquals(124.5, WorkoutCredit.credit(day, logged));
            diet.updateActivity(new ActivityDecision(date, null, 166, "Manual", null, "Workouts"));
            assertEquals(135, WorkoutCredit.credit(day, logged));
            assertEquals(166, day.getActivityKcal());
            assertEquals(81, day.getWeightKg());
            assertEquals(2000, day.getTargetKcal());
            diet.markActivityChanges(Set.of(date));
            assertNull(day.getActivityReviewId());
        }
    }

    @Test void reviewProtectsManualZeroAndSkipsAutomaticAndSeparateActivity() {
        var owner = UUID.randomUUID();
        var date = LocalDate.of(2026, 12, 3);
        var day = new DietDay();
        var repo = mock(DietDayRepository.class);
        when(repo.findByOwners_IdAndDeletedFalseAndDateInOrderByDateAsc(owner, Set.of(date))).thenReturn(List.of(day));
        var diet = new DietService(repo, null, null);
        try (var auth = mockStatic(AuthService.class)) {
            auth.when(AuthService::getLoggedUserId).thenReturn(owner);
            diet.markActivityChanges(Set.of(date));
            assertNull(day.getActivityReviewId());
            day.setActivityKcal(0);
            day.setActivitySource("Separate");
            diet.markActivityChanges(Set.of(date));
            assertNull(day.getActivityReviewId());
            day.setActivitySource(null);
            diet.markActivityChanges(Set.of(date));
            assertNotNull(day.getActivityReviewId());
            var invalid = new ActivityDecision(date, day.getActivityReviewId(), 0, null, -1, "Manual");
            assertEquals(400, assertThrows(ResponseStatusException.class,
                    () -> diet.updateActivity(invalid)).getStatusCode().value());
            assertEquals(0, day.getActivityKcal());
        }
    }
}
