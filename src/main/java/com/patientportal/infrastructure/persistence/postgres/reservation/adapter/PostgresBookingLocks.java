package com.patientportal.infrastructure.persistence.postgres.reservation.adapter;

import com.patientportal.application.appointment.BookingLocks;
import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.resource.model.ResourceReference;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Component
public class PostgresBookingLocks implements BookingLocks {
    private final JdbcTemplate jdbc;

    public PostgresBookingLocks(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void acquire(String patientId, List<ResourceReference> resources) {
        Stream<String> exclusiveKeys = resources.stream()
                .filter(resource -> resource.resourceType() != ResourceType.FACILITY)
                .map(resource -> "booking:resource:" + resource.resourceType() + ":" + resource.resourceId());
        long patientKey = lockKey("booking:patient:" + patientId);
        jdbc.queryForList("select pg_advisory_xact_lock(?)", patientKey);
        List<Long> keys = exclusiveKeys.map(PostgresBookingLocks::lockKey)
                .filter(key -> key != patientKey).distinct().sorted().toList();

        for (long key : keys) {
            jdbc.queryForList("select pg_advisory_xact_lock(?)", key);
        }
    }

    private static long lockKey(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).getMostSignificantBits();
    }
}
