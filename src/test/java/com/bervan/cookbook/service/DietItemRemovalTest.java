package com.bervan.cookbook.service;

import com.bervan.common.BervanBaseRepositoryImpl;
import com.bervan.common.user.User;
import com.bervan.common.user.UserToUserRelation;
import com.bervan.cookbook.model.*;
import com.bervan.cookbook.repository.DietMealItemRepository;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DietItemRemovalTest {
    @Test
    void singleAndBulkRemovalKeepRowsAndMealLinksAfterReload() {
        var config = new Configuration()
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:diet_items;MODE=MariaDB;NON_KEYWORDS=USER")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .setProperty("hibernate.hbm2ddl.halt_on_error", "true");
        List.of(User.class, UserToUserRelation.class, DietDay.class, DietMeal.class, DietMealItem.class,
                Ingredient.class, IngredientAlias.class).forEach(config::addAnnotatedClass);
        try (var factory = config.buildSessionFactory(); var db = factory.createEntityManager()) {
            var repos = new JpaRepositoryFactory(db);
            repos.setRepositoryBaseClass(BervanBaseRepositoryImpl.class);
            var items = repos.getRepository(DietMealItemRepository.class);
            var service = new DietService(null, null, items);
            var day = new DietDay();
            day.setId(UUID.randomUUID());
            day.setDate(LocalDate.of(2027, 1, 1));
            var meal = new DietMeal();
            meal.setId(UUID.randomUUID());
            meal.setDietDay(day);
            meal.setMealType(DietMeal.MealType.LUNCH);
            day.getMeals().add(meal);
            var removed = add(meal, 100);
            var kept = add(meal, 250);
            db.getTransaction().begin();
            var owner = new User();
            owner.setId(UUID.randomUUID());
            db.persist(owner);
            day.addOwner(owner);
            meal.addOwner(owner);
            meal.getItems().forEach(item -> item.addOwner(owner));
            db.persist(day);
            db.getTransaction().commit();
            db.clear();

            db.getTransaction().begin();
            var loaded = db.find(DietDay.class, day.getId());
            service.removeItem(loaded, UUID.randomUUID());
            assertEquals(350, service.totalKcal(loaded));
            service.removeItem(loaded, removed.getId());
            service.removeItem(loaded, removed.getId());
            db.getTransaction().commit();
            db.clear();

            var saved = db.find(DietMealItem.class, removed.getId());
            assertTrue(saved.isDeleted());
            assertEquals(meal.getId(), saved.getMeal().getId());
            assertFalse(db.find(DietMealItem.class, kept.getId()).isDeleted());
            var reloaded = db.find(DietDay.class, day.getId());
            assertEquals(250, service.totalKcal(reloaded));
            db.getTransaction().begin();
            service.clearItems(reloaded);
            db.getTransaction().commit();
            db.clear();

            assertEquals(2, db.find(DietMeal.class, meal.getId()).getItems().size());
            assertTrue(db.find(DietMealItem.class, kept.getId()).isDeleted());
            assertEquals(0, service.totalKcal(db.find(DietDay.class, day.getId())));
        }
    }

    private DietMealItem add(DietMeal meal, double kcal) {
        var item = new DietMealItem();
        item.setId(UUID.randomUUID());
        item.setMeal(meal);
        item.setKcal(kcal);
        meal.getItems().add(item);
        return item;
    }
}
