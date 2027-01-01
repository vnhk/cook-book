package com.bervan.cookbook;

import com.bervan.common.BervanBaseRepositoryImpl;
import com.bervan.common.onevalue.OneValue;
import com.bervan.common.onevalue.HistoryOneValue;
import com.bervan.common.onevalue.OneValueRepository;
import com.bervan.common.config.ViewAutoConfigLoader;
import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.common.search.SearchService;
import com.bervan.common.user.User;
import com.bervan.common.user.UserToUserRelation;
import com.bervan.cookbook.api.*;
import com.bervan.cookbook.model.*;
import com.bervan.cookbook.repository.*;
import com.bervan.cookbook.service.*;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.*;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class FitnessPersistenceTest {
    static SessionFactory factory;
    final BervanDTOMapper mapper = new BervanDTOMapper(List.of(), List.of(), List.of());
    static EntityConfigValidator validator;
    final DietService diet = mock(DietService.class);
    final LocalDate date = LocalDate.of(2026, 12, 21);
    EntityManager db;
    ExerciseRestController exercises;
    TrainingPlanRestController plans;
    WorkoutSessionRestController workouts;
    HealthCheckInRestController checks;
    HealthGoalRestController goals;
    PerformanceGoalRestController targets;
    WorkoutCredit credit;
    ExerciseDto exercise;

    @BeforeAll static void schema() throws java.io.IOException {
        var views = new ViewAutoConfigLoader(List.of()).viewAutoConfig();
        for (String view : List.of("Exercise", "TrainingPlan", "WorkoutSession", "HealthCheckIn", "HealthGoal", "PerformanceGoal"))
            assertTrue(views.containsKey(view), view);
        validator = new EntityConfigValidator(views);
        var config = new Configuration()
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:fitness;MODE=MariaDB;NON_KEYWORDS=USER;DB_CLOSE_DELAY=-1")
                .setProperty("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .setProperty("hibernate.hbm2ddl.halt_on_error", "true");
        List.of(User.class, UserToUserRelation.class, OneValue.class, HistoryOneValue.class, Exercise.class, TrainingPlan.class, TrainingPlanDay.class,
                TrainingPlanExercise.class, WorkoutSession.class, WorkoutExercise.class, WorkoutSet.class,
                HealthCheckIn.class, BodyMeasurement.class, HealthGoal.class, PerformanceGoal.class).forEach(config::addAnnotatedClass);
        factory = config.buildSessionFactory();
    }

    @AfterAll static void closeFactory() {
        if (factory != null) factory.close();
    }

    private <T> T tx(Supplier<T> command) {
        db.getTransaction().begin();
        try {
            var value = command.get();
            db.getTransaction().commit();
            return value;
        } finally {
            if (db.getTransaction().isActive()) db.getTransaction().rollback();
            db.clear();
        }
    }

    private User login() {
        var user = new User();
        user.setId(UUID.randomUUID());
        tx(() -> { db.persist(user); return user; });
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, "", user.getAuthorities()));
        return user;
    }

    @BeforeEach void setup() {
        db = factory.createEntityManager();
        login();
        var repos = new JpaRepositoryFactory(db);
        repos.setRepositoryBaseClass(BervanBaseRepositoryImpl.class);
        var search = new SearchService();
        ReflectionTestUtils.setField(search, "entityManager", db);
        var access = new FitnessAccess(db);
        var library = new ExerciseService(repos.getRepository(ExerciseRepository.class), search, access,
                repos.getRepository(OneValueRepository.class));
        var program = new TrainingPlanService(repos.getRepository(TrainingPlanRepository.class), search, library, access);
        var repo = repos.getRepository(WorkoutSessionRepository.class);
        credit = new WorkoutCredit(repo);
        var training = new WorkoutSessionService(repo, search, program, library, diet, access);
        exercises = new ExerciseRestController(library, mapper, validator, access);
        plans = new TrainingPlanRestController(program, mapper, validator, access);
        workouts = new WorkoutSessionRestController(training, mapper, validator, access);
        checks = new HealthCheckInRestController(new HealthCheckInService(
                repos.getRepository(HealthCheckInRepository.class), search, access), mapper, validator, access);
        targets = new PerformanceGoalRestController(new PerformanceGoalService(
                repos.getRepository(PerformanceGoalRepository.class), search, library), mapper, validator, access);
        goals = new HealthGoalRestController(new HealthGoalService(
                repos.getRepository(HealthGoalRepository.class), search), mapper, validator, access);
        var input = new ExerciseDto();
        input.setName("Bench");
        input.setMode(TrackingMode.WEIGHT_REPS);
        exercise = (ExerciseDto) tx(() -> exercises.create(input)).getBody();
    }

    @AfterEach void close() {
        SecurityContextHolder.clearContext();
        db.close();
    }

    private WorkoutSessionDto workout() {
        var w = new WorkoutSessionDto();
        w.setName("Upper");
        w.setDate(date);
        w.setStartedAt(Instant.ofEpochMilli(9000));
        w.setRestUntil(Instant.ofEpochMilli(19000));
        var m = new WorkoutExerciseDto();
        m.setId(UUID.randomUUID());
        m.setExerciseId(exercise.getId());
        m.setTargetSets(3);
        m.setMinReps(8);
        m.setMaxReps(10);
        m.setTargetSeconds(60);
        m.setEffortLimit(Effort.HARD);
        var set = new WorkoutSetDto();
        set.setId(UUID.randomUUID());
        set.setReps(10);
        set.setKg(52.5);
        set.setEffort(Effort.RIR_2);
        set.setLastRecorded(true);
        m.setSets(List.of(set));
        w.setItems(List.of(m));
        w.setKcal(153.0);
        return w;
    }

    private WorkoutSessionDto edit(WorkoutSessionDto dto) {
        UUID previous = dto.getOperationId();
        dto.setOperationId(UUID.randomUUID());
        return (WorkoutSessionDto) tx(() -> workouts.update(dto.getId(), dto, previous)).getBody();
    }

    @Test void ownedCrudAndRetry() {
        assertEquals(1, tx(() -> exercises.list(new LinkedMultiValueMap<>(), 0, 5)).getBody().getTotalElements());
        var first = exercise.getOperationId();
        exercise.setName("Press");
        exercise.setOperationId(UUID.randomUUID());
        tx(() -> exercises.update(exercise.getId(), exercise, first));
        tx(() -> exercises.update(exercise.getId(), exercise, first));
        assertEquals("Press", tx(() -> exercises.get(exercise.getId())).getBody().getName());
        login();
        assertEquals(0, tx(() -> exercises.list(new LinkedMultiValueMap<>(), 0, 5)).getBody().getTotalElements());
        assertEquals(404, tx(() -> exercises.get(exercise.getId())).getStatusCode().value());
        assertThrows(ResponseStatusException.class, () -> tx(() -> exercises.create(exercise)));
        assertThrows(ResponseStatusException.class, () -> tx(() -> workouts.create(workout())));
    }

    @Test void twoWorkoutsOnOneDayKeepSeparateSetsAndShareDailyCredit() {
        var morning = workout();
        tx(() -> workouts.create(morning));
        morning.setFinishedAt(morning.getStartedAt().plusSeconds(1800));
        var first = edit(morning);

        var evening = workout();
        evening.setStartedAt(morning.getStartedAt().plusSeconds(36000));
        evening.setRestUntil(null);
        evening.setKcal(320.0);
        evening.getItems().get(0).getSets().get(0).setReps(5);
        tx(() -> workouts.create(evening));
        assertEquals(Map.of(date, 153.0), tx(() -> credit.totals(date, date)));
        evening.setFinishedAt(evening.getStartedAt().plusSeconds(5400));
        var second = edit(evening);

        assertNotEquals(first.getId(), second.getId());
        assertEquals(2, tx(workouts::versions).size());
        assertEquals(Map.of(date, 473.0), tx(() -> credit.totals(date, date)));
        first.setKcal(100.0);
        var corrected = edit(first);
        assertEquals(Map.of(date, 420.0), tx(() -> credit.totals(date, date)));
        assertEquals(10, corrected.getItems().get(0).getSets().get(0).getReps());
        tx(() -> workouts.remove(corrected.getId(), corrected.getOperationId()));
        var remaining = tx(() -> workouts.get(second.getId())).getBody();
        assertEquals(5, remaining.getItems().get(0).getSets().get(0).getReps());
        assertEquals(Map.of(date, 320.0), tx(() -> credit.totals(date, date)));
    }

    @Test void completionIsFinalAndDeletesAreSoft() {
        var w = workout();
        tx(() -> workouts.create(w));
        var draft = tx(() -> workouts.get(w.getId())).getBody();
        assertEquals(Effort.RIR_2, draft.getItems().get(0).getSets().get(0).getEffort());
        assertEquals(exercise.getId(), draft.getItems().get(0).getExerciseId());
        assertEquals(w.getRestUntil(), draft.getRestUntil());
        assertTrue(tx(() -> credit.totals(date, date)).isEmpty());
        verifyNoInteractions(diet);
        w.setFinishedAt(Instant.ofEpochMilli(29000));
        var completed = edit(w);
        assertEquals(Map.of(date, 153.0), tx(() -> credit.totals(date, date)));
        verify(diet).markActivityChanges(Set.of(date));
        draft.setOperationId(completed.getOperationId());
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> edit(draft)).getStatusCode().value());
        assertEquals(Map.of(date, 153.0), tx(() -> credit.totals(date, date)));
        completed.setDate(date.plusDays(1));
        var moved = edit(completed);
        verify(diet).markActivityChanges(Set.of(date, date.plusDays(1)));
        var version = tx(workouts::versions).get(0);
        assertEquals(w.getId(), version.getId());
        assertEquals(moved.getOperationId(), version.getOperationId());
        assertEquals(204, tx(() -> workouts.remove(w.getId(), moved.getOperationId())).getStatusCode().value());
        assertTrue(tx(workouts::versions).isEmpty());
        assertEquals(404, tx(() -> workouts.get(w.getId())).getStatusCode().value());
        assertTrue(tx(() -> db.find(WorkoutSession.class, w.getId()).isDeleted()));
        assertTrue(tx(() -> db.find(WorkoutSet.class, w.getItems().get(0).getSets().get(0).getId()).isDeleted()));
        assertTrue(tx(() -> credit.totals(date, date.plusDays(1))).isEmpty());
    }
    private TrainingPlanDayDto day(String name) {
        var day = new TrainingPlanDayDto();
        day.setId(UUID.randomUUID());
        day.setName(name);
        var item = new TrainingPlanExerciseDto();
        item.setId(UUID.randomUUID());
        item.setExerciseId(exercise.getId());
        item.setTargetSets(3);
        item.setMinReps(8);
        item.setMaxReps(10);
        item.setTargetSeconds(60);
        item.setEffortLimit(Effort.HARD);
        day.setItems(List.of(item));
        return day;
    }

    @Test void removingFirstDayKeepsSecondDayIdentityAndSoftDeletesTheOriginal() {
        var plan = new TrainingPlanDto();
        plan.setName("AB");
        plan.setActive(true);
        plan.setNextDate(date);
        var a = day("A");
        var b = day("B");
        plan.setDays(List.of(a, b));
        tx(() -> plans.create(plan));
        UUID previous = plan.getOperationId();
        plan.setOperationId(UUID.randomUUID());
        plan.setDays(List.of(b));
        tx(() -> plans.update(plan.getId(), plan, previous));
        var stored = tx(() -> plans.get(plan.getId())).getBody();
        assertEquals(1, stored.getDays().size());
        assertEquals(b.getId(), stored.getDays().get(0).getId());
        assertEquals(b.getItems().get(0).getId(), stored.getDays().get(0).getItems().get(0).getId());
        assertTrue(tx(() -> db.find(TrainingPlanDay.class, a.getId()).isDeleted()));
        assertTrue(tx(() -> db.find(TrainingPlanExercise.class, a.getItems().get(0).getId()).isDeleted()));
        var session = workout();
        session.setPlanId(plan.getId());
        tx(() -> workouts.create(session));
        assertEquals(plan.getId(), tx(() -> workouts.get(session.getId())).getBody().getPlanId());
    }

    @Test void invalidMeasurementsReferencesAndTimingAreRejected() throws Exception {
        var input = workout();
        input.setPlanId(UUID.randomUUID());
        assertThrows(ResponseStatusException.class, () -> tx(() -> workouts.create(input)));
        input.setPlanId(null);
        input.setFinishedAt(Instant.EPOCH);
        assertThrows(ResponseStatusException.class, () -> tx(() -> workouts.create(input)));
        input.setFinishedAt(null);
        input.getItems().get(0).getSets().get(0).setReps(-4);
        assertThrows(ResponseStatusException.class, () -> tx(() -> workouts.create(input)));
        assertThrows(com.fasterxml.jackson.databind.JsonMappingException.class, () ->
                new com.fasterxml.jackson.databind.ObjectMapper().readValue("{\"effort\":\"RPE 99\"}", WorkoutSetDto.class));
        assertEquals(0, tx(() -> workouts.list(new LinkedMultiValueMap<>(), 0, 10)).getBody().getTotalElements());
    }

    @Test void childInsertsAndReorderingDoNotChangeSetIdentityOrHistory() {
        var session = workout();
        tx(() -> workouts.create(session));
        var movement = session.getItems().get(0);
        var original = movement.getSets().get(0);
        var second = new WorkoutSetDto();
        second.setId(UUID.randomUUID());
        second.setReps(9);
        movement.setSets(List.of(second, original));
        edit(session);
        var previous = exercise.getOperationId();
        exercise.setOperationId(UUID.randomUUID());
        exercise.setName("Renamed");
        tx(() -> exercises.update(exercise.getId(), exercise, previous));
        var saved = tx(() -> workouts.get(session.getId())).getBody().getItems().get(0);
        assertEquals("Bench", saved.getExerciseName());
        assertEquals(original.getId(), saved.getSets().get(1).getId());
        assertEquals(second.getId(), saved.getSets().get(0).getId());
        movement.setSets(List.of(original));
        edit(session);
        assertTrue(tx(() -> db.find(WorkoutSet.class, second.getId()).isDeleted()));
        assertNotNull(tx(() -> db.find(WorkoutSet.class, second.getId()).getModificationDate()));
    }

    @Test void oneDraftPerAccountAndNoCrossAccountWorkoutTotals() {
        var draft = workout();
        tx(() -> workouts.create(draft));
        assertThrows(ResponseStatusException.class, () -> tx(() -> workouts.create(workout())));
        draft.setFinishedAt(Instant.ofEpochMilli(29000));
        edit(draft);
        login();
        assertTrue(tx(() -> credit.totals(date, date)).isEmpty());
        assertThrows(ResponseStatusException.class, () -> tx(() -> workouts.remove(draft.getId(), draft.getOperationId())));
    }

    @Test void checkInsAndMeasurementsUseIndependentIds() {
        var check = new HealthCheckInDto();
        check.setDate(date);
        check.setEnergy(0.0);
        var measurement = new BodyMeasurementDto();
        measurement.setId(UUID.randomUUID());
        measurement.setName("Waist");
        measurement.setCm(82.5);
        check.setMeasurements(List.of(measurement));
        tx(() -> checks.create(check));
        var saved = tx(() -> checks.get(check.getId())).getBody();
        assertEquals(measurement.getId(), saved.getMeasurements().get(0).getId());
        assertNull(saved.getSleepHours());
        assertEquals(0, saved.getEnergy());
        check.setId(UUID.randomUUID());
        check.setMeasurements(List.of());
        assertThrows(ResponseStatusException.class, () -> tx(() -> checks.create(check)));
    }

    private PerformanceGoalDto benchGoal() {
        var g = new PerformanceGoalDto();
        g.setStartDate(LocalDate.now());
        g.setMetric(PerformanceGoal.Metric.LOAD);
        g.setExerciseId(exercise.getId());
        g.setTargetValue(200);
        g.setRepetitions(1);
        return g;
    }

    @Test void independentGoalsAreVersionedAndOwned() {
        var first = benchGoal();
        tx(() -> targets.create(first));
        var second = new PerformanceGoalDto();
        second.setMetric(PerformanceGoal.Metric.INCREASE);
        second.setMeasurement("Toe");
        second.setTargetValue(6);
        second.setStartDate(LocalDate.now());
        tx(() -> targets.create(second));
        assertEquals(2, tx(() -> targets.list(new LinkedMultiValueMap<>(), 0, 20)).getBody().getTotalElements());
        assertEquals("Toe", tx(() -> targets.get(second.getId())).getBody().getMeasurement());
        assertThrows(ResponseStatusException.class, () -> tx(() -> exercises.remove(exercise.getId(), exercise.getOperationId())));
        var previous = first.getOperationId();
        first.setArchived(true);
        first.setOperationId(UUID.randomUUID());
        tx(() -> targets.update(first.getId(), first, previous));
        assertTrue(tx(() -> targets.get(first.getId())).getBody().isArchived());
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.remove(first.getId(), previous)));
        tx(() -> targets.remove(first.getId(), first.getOperationId()));
        assertEquals(404, tx(() -> targets.get(first.getId())).getStatusCode().value());
        login();
        assertEquals(404, tx(() -> targets.get(second.getId())).getStatusCode().value());
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(benchGoal())));
    }

    @Test void validatesGoalUnitsAndIntervals() {
        var g = benchGoal();
        g.setRepetitions(0);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setRepetitions(null);
        g.setMetric(PerformanceGoal.Metric.DISTANCE);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setExerciseId(null);
        g.setMetric(PerformanceGoal.Metric.WORKOUTS);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setCadence(PerformanceGoal.Interval.WEEK);
        g.setTargetValue(3.2);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setTargetValue(3);
        tx(() -> targets.create(g));
        assertEquals(PerformanceGoal.Interval.WEEK, tx(() -> targets.get(g.getId())).getBody().getCadence());
    }

    @Test void trainingDayGoalsHaveSeparateLimitsFromWorkoutCounts() {
        var g = benchGoal();
        g.setMetric(PerformanceGoal.Metric.TRAINING_DAYS);
        g.setRepetitions(null);
        g.setTargetValue(3);
        g.setCadence(PerformanceGoal.Interval.WEEK);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setExerciseId(null);
        g.setCadence(null);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setCadence(PerformanceGoal.Interval.WEEK);
        for (double invalid : new double[]{0, 1.5, 8}) {
            g.setTargetValue(invalid);
            assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        }
        g.setTargetValue(3);
        tx(() -> targets.create(g));
        var saved = tx(() -> targets.get(g.getId())).getBody();
        assertEquals(PerformanceGoal.Metric.TRAINING_DAYS, saved.getMetric());
        assertEquals(3, saved.getTargetValue());
        assertNull(saved.getExerciseId());
        var previous = saved.getOperationId();
        saved.setOperationId(UUID.randomUUID());
        saved.setMetric(PerformanceGoal.Metric.WORKOUTS);
        saved.setTargetValue(8);
        tx(() -> targets.update(saved.getId(), saved, previous));
        assertEquals(8, tx(() -> targets.get(saved.getId())).getBody().getTargetValue());
    }

    @Test void elapsedWorkoutTimeRequiresAPeriodAndNoExercise() {
        var g = benchGoal();
        g.setMetric(PerformanceGoal.Metric.WORKOUT_TIME);
        g.setRepetitions(null);
        g.setTargetValue(18000);
        g.setCadence(PerformanceGoal.Interval.WEEK);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setExerciseId(null);
        g.setCadence(null);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setCadence(PerformanceGoal.Interval.YEAR);
        g.setTargetValue(1.5);
        assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
        g.setTargetValue(720000);
        tx(() -> targets.create(g));
        var saved = tx(() -> targets.get(g.getId())).getBody();
        assertEquals(PerformanceGoal.Interval.YEAR, saved.getCadence());
        assertEquals(720000, saved.getTargetValue());
        assertNull(saved.getExerciseId());
    }

    @Test void cardioTargetsAllowDecimalSpeedAndWholeSecondsPerKilometer() {
        var input = new ExerciseDto();
        input.setName("Cycling");
        input.setMode(TrackingMode.CARDIO);
        var bike = (ExerciseDto) tx(() -> exercises.create(input)).getBody();
        for (var metric : List.of(PerformanceGoal.Metric.SPEED, PerformanceGoal.Metric.PACE)) {
            var g = benchGoal();
            g.setMetric(metric);
            g.setRepetitions(null);
            assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
            g.setExerciseId(bike.getId());
            g.setCadence(PerformanceGoal.Interval.MONTH);
            assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
            g.setCadence(null);
            g.setTargetValue(30.5);
            if (metric == PerformanceGoal.Metric.PACE) {
                assertThrows(ResponseStatusException.class, () -> tx(() -> targets.create(g)));
                g.setTargetValue(300);
            }
            tx(() -> targets.create(g));
            var saved = tx(() -> targets.get(g.getId())).getBody();
            assertEquals(metric, saved.getMetric());
            assertEquals(g.getTargetValue(), saved.getTargetValue());
        }
    }

    @Test void replacingGoalPausesPreviousAndRejectsStaleEdits() {
        var first = new HealthGoalDto();
        first.setStatus(GoalStatus.ACTIVE);
        first.setBaselineKg(85);
        first.setTargetKg(75);
        first.setStartDate(date);
        first.setDirection(GoalDirection.LOSE);
        tx(() -> goals.create(first));
        var second = new HealthGoalDto();
        second.setStartDate(date);
        second.setStatus(GoalStatus.ACTIVE);
        second.setDirection(GoalDirection.GAIN);
        second.setBaselineKg(65);
        second.setTargetKg(70);
        tx(() -> goals.create(second));
        assertEquals(GoalStatus.PAUSED, tx(() -> goals.get(first.getId())).getBody().getStatus());
        var previous = first.getOperationId();
        first.setOperationId(UUID.randomUUID());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> tx(() -> goals.update(first.getId(), first, previous))).getStatusCode().value());
    }

    @Test void initialDraftHasAnEmptyListAndCanBeRetried() {
        var draft = workout();
        draft.setId(UUID.randomUUID());
        draft.setOperationId(UUID.randomUUID());
        draft.setItems(List.of());
        var created = (WorkoutSessionDto) tx(() -> workouts.create(draft)).getBody();
        assertEquals(draft.getId(), created.getId());
        assertEquals(draft.getOperationId(), created.getOperationId());
        assertEquals(List.of(), created.getItems());
        tx(() -> workouts.create(draft));
        var page = tx(() -> workouts.list(new LinkedMultiValueMap<>(), 0, 10)).getBody();
        assertEquals(1, page.getTotalElements());
        assertEquals(List.of(), page.getContent().get(0).getItems());
        var previous = draft.getOperationId();
        draft.setItems(workout().getItems());
        edit(draft);
        var retry = (WorkoutSessionDto) tx(() -> workouts.update(draft.getId(), draft, previous)).getBody();
        assertEquals(draft.getOperationId(), retry.getOperationId());
        assertEquals(1, retry.getItems().get(0).getSets().size());
    }

    @Test void baseControllerValidatesExerciseUsingViewConfig() {
        var input = new ExerciseDto();
        input.setMode(TrackingMode.REPS);
        assertEquals(400, tx(() -> exercises.create(input)).getStatusCode().value());
        var filters = new LinkedMultiValueMap<String, String>();
        filters.add("filter", "Bench");
        assertEquals(1, tx(() -> exercises.list(filters, 0, 10)).getBody().getTotalElements());
        filters.set("filter", "Empty");
        assertEquals(0, tx(() -> exercises.list(filters, 0, 10)).getBody().getTotalElements());
    }

    @Test void nestedSetsCannotBeSharedBetweenMovements() {
        var draft = workout();
        var first = draft.getItems().get(0);
        var second = workout().getItems().get(0);
        second.setSets(first.getSets());
        draft.setItems(List.of(first, second));
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> tx(() -> workouts.create(draft))).getStatusCode().value());
        assertTrue(tx(workouts::versions).isEmpty());
        draft.setItems(List.of(first));
        tx(() -> workouts.create(draft));
        draft.setItems(List.of(second));
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> edit(draft)).getStatusCode().value());
        var stored = tx(() -> workouts.get(draft.getId())).getBody();
        assertEquals(first.getId(), stored.getItems().get(0).getId());
    }

    @Test void workoutHttpContractUsesPagedSearchAndVersionedUpdates() throws Exception {
        var json = Jackson2ObjectMapperBuilder.json()
                .featuresToDisable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();
        var mvc = MockMvcBuilders.standaloneSetup(workouts, exercises, plans, checks, goals)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json)).build();
        var draft = workout();
        draft.setId(UUID.randomUUID());
        draft.setOperationId(UUID.randomUUID());
        String path = "/api/cook-book/workouts";
        db.getTransaction().begin();
        try {
            mvc.perform(get("/api/cook-book/exercises"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].name").value("Bench"));
            mvc.perform(get("/api/cook-book/exercises/{id}", exercise.getId()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Bench"));
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(draft)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(draft.getId().toString()))
                    .andExpect(jsonPath("$.startedAt").value("1970-01-01T00:00:09Z"))
                    .andExpect(jsonPath("$.items[0].sets[0].effort").value("RIR_2"));
            db.flush();
            db.clear();
            mvc.perform(get(path).param("size", "10").param("page", "0"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalPages").value(1))
                    .andExpect(jsonPath("$.content[0].items[0].exerciseId").value(exercise.getId().toString()));
            var previous = draft.getOperationId();
            draft.setOperationId(UUID.randomUUID());
            draft.setFinishedAt(Instant.ofEpochMilli(29000));
            mvc.perform(put(path + "/{id}", draft.getId()).header("X-Previous-Operation", previous)
                            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(draft)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.operationId").value(draft.getOperationId().toString()));
            mvc.perform(get(path + "/versions")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].operationId").value(draft.getOperationId().toString()));
            mvc.perform(delete(path + "/{id}", draft.getId()).header("X-Previous-Operation", previous))
                    .andExpect(status().isConflict());
            mvc.perform(delete(path + "/{id}", draft.getId()).header("X-Previous-Operation", draft.getOperationId()))
                    .andExpect(status().isNoContent());
        } finally {
            db.getTransaction().rollback();
        }
    }

    @Test void starterLibraryIsPrivateAndIdempotent() {
        login();
        tx(exercises::initializeLibrary);
        tx(exercises::initializeLibrary);
        var page = tx(() -> exercises.list(new LinkedMultiValueMap<>(), 0, 3)).getBody();
        assertEquals(10, page.getTotalElements());
        assertEquals(3, page.getContent().size());
    }

    @Test void exerciseDefaultsSurviveReloadWithoutChangingPlanOrSessionTargets() {
        var previous = exercise.getOperationId();
        exercise.setOperationId(UUID.randomUUID());
        exercise.setDefaultSets(5);
        tx(() -> exercises.update(exercise.getId(), exercise, previous));
        assertEquals(5, tx(() -> exercises.get(exercise.getId())).getBody().getDefaultSets());
        assertEquals(5, tx(() -> exercises.list(new LinkedMultiValueMap<>(), 0, 5))
                .getBody().getContent().get(0).getDefaultSets());
        var draft = (WorkoutSessionDto) tx(() -> workouts.create(workout())).getBody();
        assertEquals(3, draft.getItems().get(0).getTargetSets());
        var last = exercise.getOperationId();
        exercise.setOperationId(UUID.randomUUID());
        exercise.setDefaultSets(0);
        assertThrows(ResponseStatusException.class, () -> tx(() -> exercises.update(exercise.getId(), exercise, last)));
        assertEquals(5, tx(() -> exercises.get(exercise.getId())).getBody().getDefaultSets());
        login();
        assertEquals(404, tx(() -> exercises.get(exercise.getId())).getStatusCode().value());
    }

    @Test void skippedMovementsKeepTheirSetsAndExistingMetadataWhenEdited() throws Exception {
        var draft = workout();
        draft.setNotes("Whole workout");
        draft.getItems().get(0).setSkipped(true);
        var saved = (WorkoutSessionDto) tx(() -> workouts.create(draft)).getBody();
        var id = saved.getItems().get(0).getId();
        tx(() -> {
            var old = db.find(WorkoutExercise.class, id);
            old.setNotes("Legacy note");
            old.setSupersetGroup("A");
            return old;
        });
        var updated = edit(saved);
        assertEquals("Whole workout", updated.getNotes());
        var item = updated.getItems().get(0);
        assertTrue(item.isSkipped());
        assertEquals(1, item.getSets().size());
        var json = Jackson2ObjectMapperBuilder.json().build().valueToTree(item);
        assertFalse(json.has("notes"));
        assertFalse(json.has("supersetGroup"));
        var stored = tx(() -> db.find(WorkoutExercise.class, id));
        assertEquals("Legacy note", stored.getNotes());
        assertEquals("A", stored.getSupersetGroup());
    }
}
