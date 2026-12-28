package com.bervan.cookbook.service;

import com.bervan.common.search.SearchQueryOption;
import com.bervan.common.search.SearchRequest;
import com.bervan.common.search.SearchService;
import com.bervan.common.search.model.SearchOperation;
import com.bervan.common.search.model.SearchResponse;
import com.bervan.common.service.BaseService;
import com.bervan.common.service.AuthService;
import com.bervan.cookbook.model.DietDay;
import com.bervan.cookbook.model.DietMeal;
import com.bervan.cookbook.model.DietMealItem;
import com.bervan.cookbook.repository.DietDayRepository;
import com.bervan.cookbook.repository.DietMealItemRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Set;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DietService extends BaseService<UUID, DietDay> {

    private final DietDayRepository days;
    private final DietMealItemRepository dietMealItemRepository;

    public DietService(DietDayRepository repository, SearchService searchService,
                       DietMealItemRepository dietMealItemRepository) {
        super(repository, searchService);
        this.days = repository;
        this.dietMealItemRepository = dietMealItemRepository;
    }

    public record ActivityDecision(LocalDate date, UUID activityReviewId, Integer previousKcal,
                                   String previousSource, Integer activityKcal, String activitySource) {}

    // Called in the same transaction as the workout change. Never create a Diet day for a review.
    @Transactional
    public void markActivityChanges(Set<LocalDate> dates) {
        if (dates.isEmpty()) return;
        for (var day : days.findByOwners_IdAndDeletedFalseAndDateInOrderByDateAsc(AuthService.getLoggedUserId(), dates)) {
            if (day.getActivityKcal() != null && !"Workouts".equals(day.getActivitySource())
                    && !"Separate".equals(day.getActivitySource())) {
                day.setActivityReviewId(UUID.randomUUID());
            }
        }
    }

    public List<DietDay> pendingActivityReviews() {
        return days.findByOwners_IdAndDeletedFalseAndActivityReviewIdIsNotNullOrderByDateAsc(AuthService.getLoggedUserId());
    }

    @Transactional
    public DietDay updateActivity(ActivityDecision input) {
        boolean manual = "Manual".equals(input.activitySource());
        if (input.date() == null || (!manual && !"Workouts".equals(input.activitySource()))
                || (manual && (input.activityKcal() == null || input.activityKcal() < 0)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid daily activity");

        var day = days.findByOwners_IdAndDeletedFalseAndDateInOrderByDateAsc(
                AuthService.getLoggedUserId(), Set.of(input.date())).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!Objects.equals(input.activityReviewId(), day.getActivityReviewId())
                || !Objects.equals(input.previousKcal(), day.getActivityKcal())
                || !Objects.equals(input.previousSource(), day.getActivitySource()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Activity changed. Review the latest totals.");

        if (manual) day.setActivityKcal(input.activityKcal());
        day.setActivitySource(input.activitySource());
        day.setActivityReviewId(null);
        return day;
    }

    public DietDay getOrCreateDay(LocalDate date) {
        return findByDateAndDeletedFalse(date).orElseGet(() -> save(defaults(date)));
    }

    DietDay defaults(LocalDate date) {
        DietDay day = new DietDay();
        day.setId(UUID.randomUUID());
        day.setDate(date);
        days.findFirstByOwners_IdAndDeletedFalseAndTargetKcalIsNotNullAndDateBetweenOrderByDateDesc(
                AuthService.getLoggedUserId(), date.minusDays(31), date.minusDays(1)).ifPresent(prev -> {
            day.setTargetKcal(prev.getTargetKcal());
            day.setEstimatedDailyKcal(prev.getEstimatedDailyKcal());
            day.setTargetProtein(prev.getTargetProtein());
            day.setTargetCarbs(prev.getTargetCarbs());
            day.setTargetFat(prev.getTargetFat());
            day.setTargetFiber(prev.getTargetFiber());
            day.setActivityKcalPercent(prev.getActivityKcalPercent());
            day.setAge(prev.getAge());
            day.setGender(prev.getGender());
            day.setHeightCm(prev.getHeightCm());
            day.setActivityLevel(prev.getActivityLevel());
        });
        return day;
    }

    public Optional<DietDay> findByDateAndDeletedFalse(LocalDate date) {
        SearchRequest searchRequest = new SearchRequest();
        SearchQueryOption searchQueryOption = new SearchQueryOption();
        searchQueryOption.setEntityToFind(DietDay.class);
        searchRequest.addCriterion("BY_DATE", DietDay.class, "date", SearchOperation.EQUALS_OPERATION, date);
        SearchResponse<DietDay> search = searchService.search(searchRequest, searchQueryOption);
        return search.getFirstResult();
    }

    public DietMeal getOrCreateMeal(DietDay day, DietMeal.MealType type) {
        return day.getMeals().stream()
                .filter(m -> m.getMealType() == type && !Boolean.TRUE.equals(m.isDeleted()))
                .findFirst()
                .orElseGet(() -> {
                    DietMeal meal = new DietMeal();
                    meal.setId(UUID.randomUUID());
                    meal.setMealType(type);
                    meal.setDietDay(day);
                    day.getOwners().forEach(meal::addOwner);
                    day.getMeals().add(meal);
                    save(day);
                    return day.getMeals().stream()
                            .filter(m -> m.getMealType() == type && !Boolean.TRUE.equals(m.isDeleted()))
                            .findFirst().orElseThrow();
                });
    }

    public void addItemToMeal(DietDay day, DietMeal meal, DietMealItem item) {
        item.setId(UUID.randomUUID());
        item.setMeal(meal);
        day.getOwners().forEach(item::addOwner);
        meal.getItems().add(item);
        save(day);
    }

    public void removeItem(DietDay day, DietMealItem item) {
        day.getMeals().forEach(meal -> meal.getItems().removeIf(i -> i.getId().equals(item.getId())));
        item.setDeleted(true);
        dietMealItemRepository.save(item);
        save(day);
    }

    public void updateDayTargets(DietDay day, Integer targetKcal, Integer estimatedDailyKcal,
                                 Integer targetProtein, Integer targetCarbs, Integer targetFat,
                                 Integer targetFiber, Integer activityKcal, Integer activityKcalPercent,
                                 Double weightKg, String notes, Integer age, String gender,
                                 Integer heightCm, String activityLevel) {
        day.setTargetKcal(targetKcal);
        day.setEstimatedDailyKcal(estimatedDailyKcal);
        day.setTargetProtein(targetProtein);
        day.setTargetCarbs(targetCarbs);
        day.setTargetFat(targetFat);
        day.setTargetFiber(targetFiber);
        day.setActivityKcal(activityKcal);
        day.setActivityKcalPercent(activityKcalPercent);
        day.setWeightKg(weightKg);
        day.setNotes(notes);
        day.setAge(age);
        day.setGender(gender);
        day.setHeightCm(heightCm);
        day.setActivityLevel(activityLevel);
        save(day);
    }

    public void copyMealItems(DietDay targetDay, DietMeal.MealType targetType,
                              LocalDate sourceDate, DietMeal.MealType sourceType) {
        Optional<DietDay> sourceOpt = findByDate(sourceDate);
        if (sourceOpt.isEmpty()) return;
        DietDay sourceDay = sourceOpt.get();
        DietMeal sourceMeal = sourceDay.getMeals().stream()
                .filter(m -> m.getMealType() == sourceType && !Boolean.TRUE.equals(m.isDeleted()))
                .findFirst().orElse(null);
        if (sourceMeal == null) return;

        java.util.List<DietMealItem> sourceItems = sourceMeal.getItems().stream()
                .filter(i -> !Boolean.TRUE.equals(i.isDeleted()))
                .toList();
        if (sourceItems.isEmpty()) return;

        getOrCreateMeal(targetDay, targetType);
        DietDay freshTarget = getOrCreateDay(targetDay.getDate());
        DietMeal targetMeal = freshTarget.getMeals().stream()
                .filter(m -> m.getMealType() == targetType && !Boolean.TRUE.equals(m.isDeleted()))
                .findFirst().orElseThrow();

        for (DietMealItem source : sourceItems) {
            DietMealItem copy = new DietMealItem();
            copy.setId(UUID.randomUUID());
            copy.setDescription(source.getDescription());
            copy.setKcal(source.getKcal());
            copy.setProtein(source.getProtein());
            copy.setFat(source.getFat());
            copy.setCarbs(source.getCarbs());
            copy.setFiber(source.getFiber());
            copy.setIngredient(source.getIngredient());
            copy.setAmountGrams(source.getAmountGrams());
            copy.setMeal(targetMeal);
            freshTarget.getOwners().forEach(copy::addOwner);
            targetMeal.getItems().add(copy);
        }
        save(freshTarget);
    }

    public Optional<DietDay> findByDate(LocalDate date) {
        return findByDateAndDeletedFalse(date);
    }

    public List<DietDay> getRange(LocalDate from, LocalDate to) {
        return days.findByOwners_IdAndDeletedFalseAndDateBetweenOrderByDateAsc(
                AuthService.getLoggedUserId(), from, to);
    }

    public List<DietDayRepository.WeighIn> weights(LocalDate from, LocalDate to) {
        return days.weights(AuthService.getLoggedUserId(), from, to);
    }

    public double totalKcal(DietDay day) {
        return day.getMeals().stream()
                .filter(m -> !Boolean.TRUE.equals(m.isDeleted()))
                .flatMap(m -> m.getItems().stream())
                .filter(i -> !Boolean.TRUE.equals(i.isDeleted()))
                .mapToDouble(DietMealItem::getEffectiveKcal)
                .sum();
    }

    public double totalProtein(DietDay day) {
        return day.getMeals().stream()
                .filter(m -> !Boolean.TRUE.equals(m.isDeleted()))
                .flatMap(m -> m.getItems().stream())
                .filter(i -> !Boolean.TRUE.equals(i.isDeleted()))
                .mapToDouble(DietMealItem::getEffectiveProtein)
                .sum();
    }

    public double totalFat(DietDay day) {
        return day.getMeals().stream()
                .filter(m -> !Boolean.TRUE.equals(m.isDeleted()))
                .flatMap(m -> m.getItems().stream())
                .filter(i -> !Boolean.TRUE.equals(i.isDeleted()))
                .mapToDouble(DietMealItem::getEffectiveFat)
                .sum();
    }

    public double totalCarbs(DietDay day) {
        return day.getMeals().stream()
                .filter(m -> !Boolean.TRUE.equals(m.isDeleted()))
                .flatMap(m -> m.getItems().stream())
                .filter(i -> !Boolean.TRUE.equals(i.isDeleted()))
                .mapToDouble(DietMealItem::getEffectiveCarbs)
                .sum();
    }

    public double totalFiber(DietDay day) {
        return day.getMeals().stream()
                .filter(m -> !Boolean.TRUE.equals(m.isDeleted()))
                .flatMap(m -> m.getItems().stream())
                .filter(i -> !Boolean.TRUE.equals(i.isDeleted()))
                .mapToDouble(DietMealItem::getEffectiveFiber)
                .sum();
    }

    public void deleteDay(LocalDate day) {
        findByDateAndDeletedFalse(day).ifPresent(d -> {
            d.setDeleted(true);
            d.getMeals().forEach(m -> m.setDeleted(true));
            d.getMeals().forEach(m -> m.getItems().forEach(i -> i.setDeleted(true)));
            save(d);
        });
    }
}
