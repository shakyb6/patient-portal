package com.patientportal.infrastructure.persistence.postgres.resource.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "working_schedules")
public class WorkingScheduleJpaEntity {
    @EmbeddedId
    private WorkingScheduleJpaId id;

    @Version
    private Long version;

    @ElementCollection
    @CollectionTable(name = "working_schedule_periods", joinColumns = {
            @JoinColumn(name = "resource_type", referencedColumnName = "resource_type"),
            @JoinColumn(name = "resource_id", referencedColumnName = "resource_id")
    })
    @OrderColumn(name = "period_position", nullable = false)
    private List<WorkingPeriodEmbeddable> periods = new ArrayList<>();

    protected WorkingScheduleJpaEntity() {
    }

    public WorkingScheduleJpaEntity(WorkingScheduleJpaId id, List<WorkingPeriodEmbeddable> periods) {
        this.id = id;
        this.periods.addAll(periods);
    }

    public WorkingScheduleJpaId getId() {
        return id;
    }

    public List<WorkingPeriodEmbeddable> getPeriods() {
        return Collections.unmodifiableList(periods);
    }

    public void replacePeriods(List<WorkingPeriodEmbeddable> replacement) {
        if (!periods.equals(replacement)) {
            periods.clear();
            periods.addAll(replacement);
        }
    }
}
