package dev.patchday.controller;

import dev.patchday.dto.ComplianceResponse;
import dev.patchday.service.ComplianceService;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Produces;

/** Fleet-wide and per-group compliance, computed on demand. */
@Controller("/api/compliance")
@Produces(MediaType.APPLICATION_JSON)
public class ComplianceController {

    private final ComplianceService complianceService;

    public ComplianceController(ComplianceService complianceService) {
        this.complianceService = complianceService;
    }

    @Get("/groups")
    public ComplianceResponse groups() {
        return complianceService.compliance();
    }
}
