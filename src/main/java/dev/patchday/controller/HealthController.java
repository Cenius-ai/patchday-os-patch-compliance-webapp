package dev.patchday.controller;

import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Produces;

import java.util.Map;

/** Liveness probe used by operators (and by the smoke script). */
@Controller
@Produces(MediaType.APPLICATION_JSON)
public class HealthController {

    @Get("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "patchday");
    }

    @Get("/api/health")
    public Map<String, String> apiHealth() {
        return Map.of("status", "UP", "service", "patchday");
    }
}
