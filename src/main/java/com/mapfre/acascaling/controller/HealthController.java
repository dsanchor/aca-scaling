package com.mapfre.acascaling.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/")
public class HealthController {

    @GetMapping
    public Map<String, Object> root() {
        return Map.of(
                "service", "ACA Scaling Load Test API",
                "version", "1.0.0",
                "status", "running",
                "endpoints", Map.of(
                        "memory", "/api/v1/load-test/memory",
                        "cpu", "/api/v1/load-test/cpu",
                        "status", "/api/v1/load-test/status",
                        "combined", "/api/v1/load-test/combined",
                        "gradual", "/api/v1/load-test/memory/gradual",
                        "health", "/actuator/health",
                        "metrics", "/actuator/metrics"),
                "timestamp", System.currentTimeMillis());
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
