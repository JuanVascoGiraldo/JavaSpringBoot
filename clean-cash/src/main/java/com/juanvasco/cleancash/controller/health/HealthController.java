package com.juanvasco.cleancash.controller.health;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Health check (public) used by Docker and load balancers. Documentation in {@link HealthApi}. */
@RestController
public class HealthController implements HealthApi {

    @Override
    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of();
    }
}
