package com.patientportal.infrastructure.persistence.postgres.resource.mapper;

import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.WorkingPeriod;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.WorkingPeriodEmbeddable;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.WorkingScheduleJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.WorkingScheduleJpaId;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.util.List;

@Component
public class WorkingScheduleMapper {
    public WorkingScheduleJpaId toId(ResourceReference resource) {
        return new WorkingScheduleJpaId(resource.resourceType(), resource.resourceId());
    }

    public WorkingSchedule toDomain(WorkingScheduleJpaEntity entity) {
        WorkingScheduleJpaId id = entity.getId();
        List<WorkingPeriod> periods = entity.getPeriods().stream()
                .map(period -> new WorkingPeriod(period.day(), LocalTime.ofNanoOfDay(period.startNanos()),
                        LocalTime.ofNanoOfDay(period.endNanos())))
                .toList();
        return WorkingSchedule.restore(new ResourceReference(id.resourceType(), id.resourceId()), periods);
    }

    public WorkingScheduleJpaEntity toNewEntity(WorkingSchedule schedule) {
        return new WorkingScheduleJpaEntity(toId(schedule.getResource()), toPeriodRows(schedule));
    }

    public void updateEntity(WorkingSchedule schedule, WorkingScheduleJpaEntity entity) {
        entity.replacePeriods(toPeriodRows(schedule));
    }

    private static List<WorkingPeriodEmbeddable> toPeriodRows(WorkingSchedule schedule) {
        return schedule.getPeriods().stream()
                .map(period -> new WorkingPeriodEmbeddable(
                        period.day(), period.startTime().toNanoOfDay(), period.endTime().toNanoOfDay()))
                .toList();
    }
}
