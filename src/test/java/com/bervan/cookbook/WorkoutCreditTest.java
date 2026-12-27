package com.bervan.cookbook;
import com.bervan.cookbook.model.DietDay;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class WorkoutCreditTest {
    @Test void appliesDailyPercentageOnceAndProtectsWatchTotals() throws Exception {
        var totals = WorkoutCredit.sum(new ObjectMapper().readTree("""
                [{"id":"a","date":"2026-01-01","ended":1,"kcal":"300"},
                 {"id":"a","date":"2026-01-01","ended":1,"kcal":"300"},
                 {"id":"b","date":"2026-01-01","ended":1,"kcal":"100"}]
                """));
        var d = new DietDay();
        d.setDate(LocalDate.of(2026,1,1));
        d.setActivityKcalPercent(75);
        assertEquals(300, WorkoutCredit.credit(d, totals));
        d.setActivityKcal(0);
        assertEquals(0, WorkoutCredit.credit(d, totals));
        d.setActivityKcal(600);
        assertEquals(450, WorkoutCredit.credit(d, totals));
        d.setActivitySource("Separate");
        assertEquals(750, WorkoutCredit.credit(d, totals));
        d.setActivitySource("Workouts");
        assertEquals(300, WorkoutCredit.credit(d, totals));
        d.setDate(d.getDate().plusDays(1));
        assertEquals(0, WorkoutCredit.credit(d, totals));
    }
}
