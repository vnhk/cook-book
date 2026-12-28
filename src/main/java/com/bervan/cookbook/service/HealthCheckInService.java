package com.bervan.cookbook.service;

import com.bervan.common.search.SearchService;
import com.bervan.common.service.AuthService;
import com.bervan.common.service.BaseService;
import com.bervan.cookbook.api.HealthCheckInDto;
import com.bervan.cookbook.model.BodyMeasurement;
import com.bervan.cookbook.model.HealthCheckIn;
import com.bervan.cookbook.repository.HealthCheckInRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.bervan.cookbook.service.FitnessAccess.*;

@Service
public class HealthCheckInService extends BaseService<UUID, HealthCheckIn> {
    private final HealthCheckInRepository checks;
    private final FitnessAccess access;

    public HealthCheckInService(HealthCheckInRepository checks, SearchService search, FitnessAccess access) {
        super(checks, search);
        this.checks = checks;
        this.access = access;
    }

    @Transactional
    public HealthCheckIn saveCheck(HealthCheckIn row, HealthCheckInDto input) {
        require(input.getDate() != null && valid(input.getSleepHours(), 24)
                && valid(input.getEnergy(), 10) && valid(input.getSoreness(), 10)
                && (input.getWaistCm() == null || validNumber(input.getWaistCm()) && input.getWaistCm() > 0), "check-in");
        checks.findByOwners_IdAndDeletedFalseAndDate(AuthService.getLoggedUserId(), input.getDate())
                .ifPresent(other -> conflict(!other.getId().equals(input.getId())));
        row.setId(input.getId());
        row.setOperationId(input.getOperationId());
        row.setDate(input.getDate());
        row.setEnergy(input.getEnergy());
        row.setSleepHours(input.getSleepHours());
        row.setSoreness(input.getSoreness());
        row.setNotes(input.getNotes());
        row.setWaistCm(input.getWaistCm());
        access.reconcile(row.getMeasurements(), input.getMeasurements(), BodyMeasurement.class, BodyMeasurement::new,
                BodyMeasurement::setPosition, (m, dto) -> {
                    require(dto.getName() != null && !dto.getName().isBlank() && validNumber(dto.getCm()) && dto.getCm() > 0, "measurement");
                    m.setCheckIn(row);
                    m.setName(dto.getName());
                    m.setCm(dto.getCm());
                }, m -> m.setDeleted(true));
        return save(row);
    }

    private boolean valid(Double value, double max) {
        return value == null || validNumber(value) && value <= max;
    }

    @Override
    public void delete(HealthCheckIn row) {
        row.getMeasurements().forEach(m -> m.setDeleted(true));
        super.delete(row);
    }
}
