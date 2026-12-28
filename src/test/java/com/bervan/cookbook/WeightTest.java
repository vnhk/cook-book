package com.bervan.cookbook;

import com.bervan.cookbook.api.Weight;
import com.bervan.cookbook.model.DietDay;
import com.bervan.cookbook.service.DietService;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WeightTest {
    @Test void weighInPreservesNutrition() {
        var service = mock(DietService.class);
        var controller = new DietRestController(service, null, null, null);
        var date = LocalDate.now();
        var day = new DietDay();
        day.setTargetKcal(2000);
        when(service.getOrCreateDay(date)).thenReturn(day);
        assertEquals(400, controller.weigh(new Weight(date, 0)).getStatusCode().value());
        controller.weigh(new Weight(date, 82.4));
        verify(service).save(day);
        assertEquals(2000, day.getTargetKcal());
        assertEquals(82.4, day.getWeightKg());
    }
}
