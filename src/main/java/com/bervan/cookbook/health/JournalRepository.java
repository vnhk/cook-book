package com.bervan.cookbook.health;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.*;

@Repository
class JournalRepository {
    private final EntityManager db;

    JournalRepository(EntityManager db) {
        this.db = db;
    }

    HealthJournal read(UUID owner) {
        return db.find(HealthJournal.class, owner, LockModeType.PESSIMISTIC_READ);
    }

    HealthJournal lock(UUID owner) {
        return db.find(HealthJournal.class, owner, LockModeType.PESSIMISTIC_WRITE);
    }

    void insert(Object row) {
        db.persist(row);
    }

    void remove(JournalEntry row) {
        db.remove(row);
    }

    <T extends JournalEntry> List<T> rows(HealthJournal journal, Class<T> type, Set<String> ids) {
        if (ids != null && ids.isEmpty()) return List.of();
        String query = "select r from " + type.getSimpleName() + " r where r.journal = :journal"
                + (ids == null ? "" : " and r.clientId in :ids")
                + (type == WorkoutSession.class ? " order by r.ended, r.started" : " order by r.clientId");
        var request = db.createQuery(query, type).setParameter("journal", journal);
        if (ids != null) request.setParameter("ids", ids);
        return request.getResultList();
    }

    WorkoutSession draft(HealthJournal journal) {
        return db.createQuery("from WorkoutSession w where w.journal = :journal and w.ended = 0", WorkoutSession.class)
                .setParameter("journal", journal).getResultStream().findFirst().orElse(null);
    }

    long activeGoals(HealthJournal journal) {
        return db.createQuery("select count(g) from HealthGoal g where g.journal = :journal and g.status = 'Active'", Long.class)
                .setParameter("journal", journal).getSingleResult();
    }

    Map<LocalDate, Double> totals(UUID owner, LocalDate from, LocalDate to) {
        var rows = db.createQuery("""
                select w.date, sum(w.kcal) from WorkoutSession w
                where w.journal.owner = :owner and w.ended > 0 and w.kcal is not null
                and w.date between :from and :to group by w.date
                """, Object[].class).setParameter("owner", owner)
                .setParameter("from", from).setParameter("to", to).getResultList();
        Map<LocalDate, Double> result = new HashMap<>();
        rows.forEach(row -> result.put((LocalDate) row[0], (Double) row[1]));
        return result;
    }
}
