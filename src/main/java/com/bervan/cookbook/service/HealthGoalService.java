package com.bervan.cookbook.service;

import com.bervan.common.search.SearchService;
import com.bervan.common.service.AuthService;
import com.bervan.common.service.BaseService;
import com.bervan.cookbook.model.GoalStatus;
import com.bervan.cookbook.model.HealthGoal;
import com.bervan.cookbook.repository.HealthGoalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.bervan.cookbook.service.FitnessAccess.require;

@Service
public class HealthGoalService extends BaseService<UUID, HealthGoal> {
    private final HealthGoalRepository goals;

    public HealthGoalService(HealthGoalRepository goals, SearchService search) {
        super(goals, search);
        this.goals = goals;
    }

    @Override
    @Transactional
    public HealthGoal save(HealthGoal goal) {
        if (!goal.isDeleted()) {
            require(goal.getDirection() != null && goal.getStatus() != null && goal.getStartDate() != null
                    && (goal.getTargetDate() == null || !goal.getTargetDate().isBefore(goal.getStartDate())), "goal");
            double base = goal.getBaselineKg();
            double target = goal.getTargetKg();
            require(Double.isFinite(base) && Double.isFinite(target) && base > 0 && target > 0
                    && switch (goal.getDirection()) {
                case LOSE -> target < base;
                case GAIN -> target > base;
                case MAINTAIN -> goal.getUpperKg() != null && Double.isFinite(goal.getUpperKg())
                        && goal.getUpperKg() >= target;
            }, "goal weights");
            if (goal.getStatus() == GoalStatus.ACTIVE) {
                for (var other : goals.findByOwners_IdAndDeletedFalseAndStatus(AuthService.getLoggedUserId(), GoalStatus.ACTIVE)) {
                    if (!other.getId().equals(goal.getId())) {
                        other.setStatus(GoalStatus.PAUSED);
                        other.setOperationId(goal.getOperationId());
                    }
                }
            }
        }
        return super.save(goal);
    }
}
