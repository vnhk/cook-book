package com.bervan.cookbook.service;

import com.bervan.common.search.SearchService;
import com.bervan.common.service.AuthService;
import com.bervan.common.service.BaseService;
import com.bervan.cookbook.api.WorkoutExerciseDto;
import com.bervan.cookbook.api.WorkoutSessionDto;
import com.bervan.cookbook.model.*;
import com.bervan.cookbook.repository.WorkoutSessionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

import static com.bervan.cookbook.service.FitnessAccess.*;

@Service
public class WorkoutSessionService extends BaseService<UUID, WorkoutSession> {
    private final WorkoutSessionRepository workouts;
    private final TrainingPlanService plans;
    private final ExerciseService exercises;
    private final DietService diet;
    private final FitnessAccess access;

    public WorkoutSessionService(WorkoutSessionRepository workouts, SearchService search, TrainingPlanService plans,
                                 ExerciseService exercises, DietService diet, FitnessAccess access) {
        super(workouts, search);
        this.workouts = workouts;
        this.plans = plans;
        this.exercises = exercises;
        this.diet = diet;
        this.access = access;
    }

    public List<WorkoutSessionRepository.WorkoutVersion> versions() {
        return workouts.versions(AuthService.getLoggedUserId());
    }

    @Transactional
    public WorkoutSession saveWorkout(WorkoutSession row, WorkoutSessionDto dto) {
        boolean complete = dto.getFinishedAt() != null;
        conflict(row.getFinishedAt() != null && !complete);
        require(dto.getDate() != null && dto.getStartedAt() != null && dto.getName() != null && !dto.getName().isBlank()
                && (!complete || !dto.getFinishedAt().isBefore(dto.getStartedAt()))
                && (dto.getKcal() == null || validNumber(dto.getKcal())) && dto.getItems() != null
                && dto.getCurrentExercise() >= 0 && dto.getCurrentExercise() < Math.max(1, dto.getItems().size()), "workout");
        if (!complete) {
            workouts.findByOwners_IdAndDeletedFalseAndFinishedAtIsNull(AuthService.getLoggedUserId())
                    .ifPresent(other -> conflict(!other.getId().equals(dto.getId())));
        }
        if (row.getId() == null) {
            if (dto.getPlanId() != null) {
                TrainingPlan plan = plans.loadById(dto.getPlanId()).orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown plan"));
                row.setPlan(plan);
                row.setPlanName(plan.getName());
            }
        } else {
            require(Objects.equals(row.getPlan() == null ? null : row.getPlan().getId(), dto.getPlanId()), "plan");
        }
        LocalDate previous = row.getFinishedAt() == null ? null : row.getDate();
        Double oldKcal = row.getKcal();
        row.setId(dto.getId());
        row.setOperationId(dto.getOperationId());
        row.setDate(dto.getDate());
        row.setName(dto.getName());
        row.setStartedAt(dto.getStartedAt());
        row.setFinishedAt(dto.getFinishedAt());
        row.setCurrentExercise(dto.getCurrentExercise());
        row.setRestUntil(complete ? null : dto.getRestUntil());
        row.setAutoRest(dto.isAutoRest());
        row.setVibrate(dto.isVibrate());
        row.setKcal(dto.getKcal());
        row.setNotes(dto.getNotes());
        var setIds = new HashSet<UUID>();
        access.reconcile(row.getItems(), dto.getItems(), WorkoutExercise.class, WorkoutExercise::new,
                WorkoutExercise::setPosition, (item, input) -> updateMovement(row, item, input, setIds), this::removeMovement);
        require(row.getItems().stream().flatMap(item -> item.getSets().stream())
                .filter(WorkoutSet::isLastRecorded).count() <= 1, "last set");
        WorkoutSession saved = save(row);
        if (complete && (!dto.getDate().equals(previous) || !Objects.equals(oldKcal, dto.getKcal()))) {
            Set<LocalDate> dates = new HashSet<>();
            if (previous != null) dates.add(previous);
            dates.add(dto.getDate());
            diet.markActivityChanges(dates);
        }
        return saved;
    }

    private void updateMovement(WorkoutSession session, WorkoutExercise item, WorkoutExerciseDto input, Set<UUID> setIds) {
        TrainingPlanService.validateTarget(input.getTargetSets(), input.getMinReps(), input.getMaxReps(),
                input.getTargetKg(), input.getTargetSeconds(), input.getRestSeconds(), input.getLoadStep(), input.getEffortLimit());
        item.setSession(session);
        if (item.getExercise() == null) {
            Exercise exercise = exercises.reference(input.getExerciseId());
            item.setExercise(exercise);
            item.setExerciseName(exercise.getName());
            item.setMode(exercise.getMode());
            item.setMuscle(exercise.getMuscle());
            item.setSecondary(exercise.getSecondary());
            item.setEquipment(exercise.getEquipment());
            item.setInstructions(exercise.getInstructions());
            item.setCues(exercise.getNotes());
        } else {
            require(item.getExercise().getId().equals(input.getExerciseId()), "workout exercise");
        }
        item.setTargetSets(input.getTargetSets());
        item.setMinReps(input.getMinReps());
        item.setMaxReps(input.getMaxReps());
        item.setTargetKg(input.getTargetKg());
        item.setTargetSeconds(input.getTargetSeconds());
        item.setRestSeconds(input.getRestSeconds());
        item.setLoadStep(input.getLoadStep());
        item.setEffortLimit(input.getEffortLimit());
        item.setSupersetGroup(input.getSupersetGroup());
        item.setNotes(input.getNotes());
        item.setSkipped(input.isSkipped());
        item.setDecision(input.getDecision());
        boolean timed = item.getMode() == TrackingMode.CARDIO || item.getMode() == TrackingMode.DURATION;
        access.reconcile(item.getSets(), input.getSets(), WorkoutSet.class, WorkoutSet::new,
                WorkoutSet::setPosition, (set, result) -> {
                    require(setIds.add(result.getId()), "workout set ID");
                    require(validNumber(result.getKg()) && result.getReps() >= 0 && validNumber(result.getSeconds())
                            && (timed ? result.getSeconds() > 0 : result.getReps() > 0)
                            && (result.getKm() == null || timed && validNumber(result.getKm())), "workout set");
                    set.setMovement(item);
                    set.setKind(Objects.requireNonNullElse(result.getKind(), SetKind.WORKING));
                    set.setEffort(result.getEffort());
                    set.setKg(result.getKg());
                    set.setReps(result.getReps());
                    set.setSeconds(result.getSeconds());
                    set.setKm(result.getKm());
                    set.setRoute(result.getRoute());
                    set.setLastRecorded(result.isLastRecorded());
                }, set -> set.setDeleted(true));
    }

    private void removeMovement(WorkoutExercise item) {
        item.setDeleted(true);
        item.getSets().forEach(set -> set.setDeleted(true));
    }

    @Override
    public void delete(WorkoutSession row) {
        row.getItems().forEach(this::removeMovement);
        super.delete(row);
        if (row.getFinishedAt() != null) diet.markActivityChanges(Set.of(row.getDate()));
    }
}
