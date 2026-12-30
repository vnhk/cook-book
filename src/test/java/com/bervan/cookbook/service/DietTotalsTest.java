package com.bervan.cookbook.service;

import com.bervan.cookbook.model.DietDay;
import com.bervan.cookbook.model.DietMeal;
import com.bervan.cookbook.model.DietMealItem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DietTotalsTest {
    @Test
    void allTotalsExcludeDeletedMealsAndItems() {
        var service = new DietService(null, null, null);
        var day = new DietDay();
        for (boolean removed : new boolean[]{true, false}) {
            var meal = new DietMeal();
            meal.setDeleted(removed);
            day.getMeals().add(meal);
            for (boolean hidden : new boolean[]{true, false}) {
                var item = new DietMealItem();
                item.setDeleted(hidden);
                item.setKcal(250.5);
                item.setProtein(12.0);
                item.setFat(8.0);
                item.setCarbs(31.0);
                item.setFiber(4.5);
                meal.getItems().add(item);
            }
        }
        assertEquals(250.5, service.totalKcal(day));
        assertEquals(12.0, service.totalProtein(day));
        assertEquals(8.0, service.totalFat(day));
        assertEquals(31.0, service.totalCarbs(day));
        assertEquals(4.5, service.totalFiber(day));
    }
}
