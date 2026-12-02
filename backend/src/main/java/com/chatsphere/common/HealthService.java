package com.chatsphere.common;

import com.chatsphere.common.dto.HealthResponse;
import java.lang.management.ManagementFactory;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Read-only health probe. Kept in a service so controllers stay free of infrastructure access
 * and later probes (Redis, Kafka) can be added in one place.
 */
@Service
public class HealthService {

    private static final Logger log = LoggerFactory.getLogger(HealthService.class);
    private static final int DB_VALIDATION_TIMEOUT_SECONDS = 2;

    private final DataSource dataSource;
    private final String service;
    private final String version;

    public HealthService(
            DataSource dataSource,
            @Value("${spring.application.name:chatsphere-api}") String service,
            @Value("${app.version:0.0.0}") String version) {
        this.dataSource = dataSource;
        this.service = service;
        this.version = version;
    }

    public HealthResponse snapshot() {
        String database = databaseStatus();
        boolean healthy = "UP".equals(database);

        return new HealthResponse(
                healthy ? "UP" : "DEGRADED",
                service,
                version,
                java.time.Instant.now(),
                database,
                ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
    }

    public boolean isHealthy(HealthResponse snapshot) {
        return "UP".equals(snapshot.status());
    }

    private String databaseStatus() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(DB_VALIDATION_TIMEOUT_SECONDS) ? "UP" : "DOWN";
        } catch (SQLException ex) {
            log.warn("Database health check failed: {}", ex.getMessage());
            return "DOWN";
        }
    }
}
