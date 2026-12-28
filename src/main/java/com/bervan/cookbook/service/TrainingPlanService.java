package com.bervan.cookbook.service;

import com.bervan.common.search.SearchService;
import com.bervan.common.service.AuthService;
import com.bervan.common.service.BaseService;
import com.bervan.cookbook.api.TrainingPlanDto;
import com.bervan.cookbook.model.*;
import com.bervan.cookbook.repository.TrainingPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.UUID;

import static com.bervan.cookbook.service.FitnessAccess.*;

@Service
public class TrainingPlanService extends BaseService<UUID, TrainingPlan> {
    private final TrainingPlanRepository plans;
    private final ExerciseService exercises;
    private final FitnessAccess access;

    public TrainingPlanService(TrainingPlanRepository plans, SearchService search, ExerciseService exercises,
                               FitnessAccess access) {
        super(plans, search);
        this.plans = plans;
        this.exercises = exercises;
        this.access = access;
    }

    @Transactional
    public TrainingPlan savePlan(TrainingPlan plan, TrainingPlanDto input) {
        require(input.getName() != null && !input.getName().isBlank() && input.getNextDate() != null
                && input.getDays() != null && input.getNextDay() >= 0 && input.getNextDay() < input.getDays().size()
                && (!input.isWeekly() || input.getDays().size() <= 7) && !(input.isArchived() && input.isActive()), "plan");
        if (input.isActive()) {
            for (var other : plans.findByOwners_IdAndDeletedFalseAndActiveTrue(AuthService.getLoggedUserId())) {
                if (!other.getId().equals(input.getId())) {
                    other.setActive(false);
                    other.setOperationId(input.getOperationId());
                }
            }
        }
        plan.setId(input.getId());
        plan.setOperationId(input.getOperationId());
        plan.setName(input.getName());
        plan.setNextDay(input.getNextDay());
        plan.setNextDate(input.getNextDate());
        plan.setWeekly(input.isWeekly());
        plan.setArchived(input.isArchived());
        plan.setActive(input.isActive());
        var itemIds = new HashSet<UUID>();
        access.reconcile(plan.getDays(), input.getDays(), TrainingPlanDay.class, TrainingPlanDay::new,
                TrainingPlanDay::setPosition, (day, dto) -> {
                    require(dto.getName() != null && !dto.getName().isBlank(), "day name");
                    day.setPlan(plan);
                    day.setName(dto.getName());
                    access.reconcile(day.getItems(), dto.getItems(), TrainingPlanExercise.class, TrainingPlanExercise::new,
                            TrainingPlanExercise::setPosition, (item, target) -> {
                                require(itemIds.add(target.getId()), "plan exercise ID");
                                validateTarget(target.getTargetSets(), target.getMinReps(), target.getMaxReps(),
                                        target.getTargetKg(), target.getTargetSeconds(), target.getRestSeconds(),
                                        target.getLoadStep(), target.getEffortLimit());
                                item.setDay(day);
                                item.setExercise(exercises.reference(target.getExerciseId()));
                                item.setTargetSets(target.getTargetSets());
                                item.setMinReps(target.getMinReps());
                                item.setMaxReps(target.getMaxReps());
                                item.setTargetKg(target.getTargetKg());
                                item.setTargetSeconds(target.getTargetSeconds());
                                item.setRestSeconds(target.getRestSeconds());
                                item.setSupersetGroup(target.getSupersetGroup());
                                item.setLoadStep(target.getLoadStep());
                                item.setEffortLimit(target.getEffortLimit());
                                item.setNotes(target.getNotes());
                            }, item -> item.setDeleted(true));
                }, this::removeDay);
        return save(plan);
    }

    static void validateTarget(int sets, int min, int max, double kg, double seconds, double rest,
                               double step, Effort limit) {
        require(sets > 0 && min >= 1 && max >= min && validNumber(kg) && validNumber(seconds) && seconds > 0
                && validNumber(rest) && validNumber(step)
                && (limit == Effort.EASY || limit == Effort.JUST_RIGHT || limit == Effort.HARD || limit == Effort.FAILURE),
                "exercise target");
    }

    private void removeDay(TrainingPlanDay day) {
        day.setDeleted(true);
        day.getItems().forEach(item -> item.setDeleted(true));
    }

    @Override
    public void delete(TrainingPlan plan) {
        plan.getDays().forEach(this::removeDay);
        plan.setActive(false);
        super.delete(plan);
    }
}
