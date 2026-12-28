package com.bervan.cookbook.health;

import com.bervan.common.service.AuthService;
import com.bervan.cookbook.service.DietService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JournalPersistenceTest {
    static SessionFactory factory;
    final ObjectMapper json = new ObjectMapper();
    final UUID owner = UUID.randomUUID();
    MockedStatic<AuthService> auth;
    EntityManager db;
    JournalService service;
    final DietService diet = mock(DietService.class);

    @BeforeAll static void createSchema() {
        var config = new Configuration()
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:journal;MODE=MariaDB;DB_CLOSE_DELAY=-1")
                .setProperty("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .setProperty("hibernate.hbm2ddl.halt_on_error", "true");
        List.of(HealthJournal.class, Exercise.class, TrainingPlan.class, TrainingPlanDay.class,
                TrainingPlanExercise.class, WorkoutSession.class, WorkoutExercise.class, WorkoutSet.class,
                HealthCheckIn.class, BodyMeasurement.class, HealthGoal.class).forEach(config::addAnnotatedClass);
        factory = config.buildSessionFactory();
    }

    @AfterAll static void closeFactory() {
        if (factory != null) factory.close();
    }

    @BeforeEach void setup() {
        auth = mockStatic(AuthService.class);
        auth.when(AuthService::getLoggedUserId).thenReturn(owner);
        db = factory.createEntityManager();
        service = new JournalService(new JournalRepository(db), new JournalMapper(json), json, diet);
    }

    @AfterEach void close() {
        auth.close();
        db.close();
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

    private ObjectNode fixture() throws Exception {
        var doc = (ObjectNode) json.readTree("""
            {"activePlan":"plan","exercises":[{"id":"bench","name":"Press","mode":"Weight + reps","rest":90}],
            "plans":[{"id":"plan","date":"2026-01-01","name":"A","days":[{"name":"Upper","items":[]}]}],
            "checks":[{"id":"2026-01-01","energy":"0","sleep":"","measurements":[{"name":"Waist","cm":"82.5"}]}],
            "goals":[{"id":"goal","direction":"Lose weight","start":"2026-01-01","base":"85","target":"75","status":"Active"}],
            "draft":{"id":"session","name":"Upper","date":"2026-01-01","started":1,"ended":0,"deadline":90001,"lastSetId":"set","kcal":"400",
            "items":[{"id":"movement","x":{"id":"bench","name":"Press","mode":"Weight + reps","rest":90},
            "count":3,"min":8,"max":10,"kg":50,"seconds":60,"rest":90,"group":"A","increment":2.5,"limit":"Hard",
            "sets":[{"id":"set","kg":52.5,"reps":10,"seconds":0,"effort":"RIR 2","kind":"Working"}]}]}}
            """);
        ((ObjectNode) doc.at("/plans/0/days/0")).withArray("items").add(doc.at("/draft/items/0"));
        return doc;
    }

    @Test void readingDietAndJournalDoesNotCreateAnEmptyAccount() {
        var date = LocalDate.of(2026, 1, 1);
        assertTrue(tx(() -> service.totals(date, date)).isEmpty());
        assertEquals(new JournalService.Snapshot(-1, json.createObjectNode()), tx(service::read));
        assertNull(tx(() -> db.find(HealthJournal.class, owner)));
        assertEquals(0, patch(-1, json.createObjectNode().putNull("draft")).revision());
    }

    @Test void firstPatchPersistsRelationalRowsAndExerciseSnapshots() throws Exception {
        var receipt = patch(-1, fixture());
        assertEquals(0, receipt.revision());
        var snapshot = tx(service::read);
        assertEquals(0, snapshot.revision());
        var data = snapshot.data();
        assertEquals("set", data.at("/draft/lastSetId").asText());
        assertEquals(90001, data.at("/draft/deadline").asLong());
        assertEquals(52.5, data.at("/draft/items/0/sets/0/kg").asDouble());
        assertEquals("RIR 2", data.at("/draft/items/0/sets/0/effort").asText());
        assertEquals("Press", data.at("/plans/0/days/0/items/0/x/name").asText());
        assertEquals("Hard", data.at("/plans/0/days/0/items/0/limit").asText());
        assertEquals("0", data.at("/checks/0/energy").asText());
        assertEquals("", data.at("/checks/0/sleep").asText());
        assertEquals("82.5", data.at("/checks/0/measurements/0/cm").asText());
        assertEquals("75", data.at("/goals/0/target").asText());
        assertEquals(snapshot, tx(service::read));
        var changed = json.createObjectNode();
        changed.putArray("exercises").addObject().put("id","bench").put("name","Edited").put("archived",true);
        patch(0, changed);
        var saved = tx(service::read);
        assertEquals("Edited", saved.data().at("/exercises/0/name").asText());
        assertEquals("Press", saved.data().at("/draft/items/0/x/name").asText());
    }

    private JournalService.Receipt patch(long revision, ObjectNode changes) {
        return tx(() -> service.change(new JournalService.Change(revision, UUID.randomUUID(), changes)));
    }

    @Test void finishRetryMoveDeleteAndIsolate() throws Exception {
        var create = fixture();
        patch(-1, create);
        var date = LocalDate.of(2026,1,1);
        assertTrue(tx(() -> service.totals(date,date)).isEmpty());
        var finish = json.createObjectNode().putNull("draft");
        ObjectNode session = (ObjectNode) create.path("draft");
        finish.putArray("sessions").add(session.put("ended",50000));
        var op = new JournalService.Change(0, UUID.randomUUID(), finish);
        var receipt = tx(() -> service.change(op));
        assertEquals(receipt, tx(() -> service.change(op)));
        assertEquals(Map.of(date,400.0), tx(() -> service.totals(date,date)));
        assertEquals(1,tx(service::read).data().path("sessions").size());
        assertEquals(409,assertThrows(ResponseStatusException.class, () -> patch(0,create)).getStatusCode().value());
        auth.when(AuthService::getLoggedUserId).thenReturn(UUID.randomUUID());
        assertEquals(-1,tx(service::read).revision());
        assertTrue(tx(() -> service.totals(date,date)).isEmpty());
        patch(-1,create.deepCopy().putNull("draft"));
        auth.when(AuthService::getLoggedUserId).thenReturn(owner);
        session.put("date","2026-01-02").put("kcal","300");
        patch(1, finish);
        assertEquals(Map.of(date.plusDays(1),300.0),tx(() -> service.totals(date,date.plusDays(1))));
        var deletion = json.createObjectNode();
        deletion.putArray("deletedSessions").add("session");
        patch(2,deletion);
        assertTrue(tx(service::read).data().path("sessions").isEmpty());
    }

    @Test void reviewOnlyChangedWorkoutDatesOnceAfterSync() throws Exception {
        var input = fixture();
        patch(-1, input);
        verifyNoInteractions(diet);
        var date = LocalDate.of(2026, 1, 1);
        var update = json.createObjectNode().putNull("draft");
        ObjectNode workout = (ObjectNode) input.path("draft");
        update.putArray("sessions").add(workout.put("ended", 50).put("kcal", "153"));
        var finish = new JournalService.Change(0, UUID.randomUUID(), update);
        tx(() -> service.change(finish));
        tx(() -> service.change(finish));
        verify(diet).markActivityChanges(Set.of(date));
        clearInvocations(diet);
        workout.put("notes", "Walk");
        patch(1, update);
        verifyNoInteractions(diet);
        workout.put("kcal", "176");
        patch(2, update);
        verify(diet).markActivityChanges(Set.of(date));
        workout.put("date", "2026-01-02");
        patch(3, update);
        verify(diet).markActivityChanges(Set.of(date, date.plusDays(1)));
        var deletion = json.createObjectNode();
        deletion.putArray("deletedSessions").add("session");
        patch(4, deletion);
        verify(diet).markActivityChanges(Set.of(date.plusDays(1)));
    }

    @Test void rejectSecondActiveGoalAndRollbackOtherChanges() throws Exception {
        var data = fixture();
        patch(-1,data);
        data.withArray("goals").add(((ObjectNode)data.at("/goals/0")).deepCopy().put("id","second"));
        data.put("activePlan","invalid");
        assertThrows(ResponseStatusException.class, () -> patch(0,data));
        assertEquals("plan",tx(service::read).data().path("activePlan").asText());
    }

    @Test void preserveSetIdentityAndOrderingAcrossReorderCorrectionAndUndo() throws Exception {
        var input = fixture();
        patch(-1, input);
        var original = tx(() -> storeDraft().items.get(0).sets.get(0).rowId);
        ObjectNode movement = (ObjectNode) input.at("/draft/items/0");
        var sets = movement.withArray("sets");
        sets.add(((ObjectNode) sets.get(0)).deepCopy().put("id", "second").put("reps", 9));
        var items = ((ObjectNode)input.path("draft")).withArray("items");
        items.insert(0, movement.deepCopy().put("id","first"));
        patch(0, input);
        assertEquals(original, tx(() -> storeDraft().items.get(1).sets.get(0).rowId));
        items.remove(0);
        sets.remove(1);
        ((ObjectNode)sets.get(0)).put("reps", 8);
        patch(1, input);
        var saved = tx(service::read).data().at("/draft/items/0/sets");
        assertEquals(1, saved.size());
        assertEquals(8, saved.get(0).path("reps").asInt());
        assertEquals(original, tx(() -> storeDraft().items.get(0).sets.get(0).rowId));
    }

    private WorkoutSession storeDraft() {
        return new JournalRepository(db).draft(db.find(HealthJournal.class, owner));
    }

    @Test void discardingDraftPreservesUnrelatedEntriesAndAdvancesRevisionOnce() throws Exception {
        patch(-1, fixture());
        ObjectNode before = tx(service::read).data().deepCopy();
        var changes = json.createObjectNode().putNull("draft");
        changes.putArray("plans");
        var request = new JournalService.Change(0, UUID.randomUUID(), changes);
        var receipt = tx(() -> service.change(request));
        assertEquals(1, receipt.revision());
        assertEquals(receipt, tx(() -> service.change(request)));
        var after = tx(service::read);
        assertEquals(1, after.revision());
        assertEquals(before.putNull("draft"), after.data());
    }
}
