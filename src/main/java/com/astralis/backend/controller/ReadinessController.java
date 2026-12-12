package com.astralis.backend.controller;

import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
public class ReadinessController {
    private final JdbcTemplate database;

    public ReadinessController(JdbcTemplate database) {
        this.database = database;
    }

    @GetMapping("/api/ready")
    public ResponseEntity<Map<String, String>> ready() {
        try {
            database.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("service", "astralis", "status", "UP"));
        } catch (DataAccessException unavailable) {
            return ResponseEntity.status(503).body(Map.of("service", "astralis", "status", "DOWN"));
        }
    }
}
