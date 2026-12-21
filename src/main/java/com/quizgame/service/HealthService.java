package com.quizgame.service;

import com.quizgame.dto.HealthResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Verifies core application and database readiness.
 */
@Service
public class HealthService {

    private final JdbcTemplate jdbcTemplate;

    public HealthService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Executes a lightweight database probe and returns the current UTC server time.
     */
    public HealthResponse checkHealth() {
        Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        String dbStatus = (result != null && result == 1) ? "UP" : "DOWN";
        String overallStatus = "UP".equals(dbStatus) ? "UP" : "DEGRADED";
        return new HealthResponse(overallStatus, dbStatus, Instant.now());
    }
}
