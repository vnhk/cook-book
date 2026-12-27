package com.bervan.cookbook;
import com.bervan.cookbook.model.DietDay;
import java.util.Map;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class WorkoutCreditTest {
    @Test void appliesDailyPercentageOnceAndProtectsWatchTotals() throws Exception {
        var totals = Map.of(LocalDate.of(2026,1,1), 400.0);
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
