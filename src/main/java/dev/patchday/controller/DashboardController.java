package dev.patchday.controller;

import dev.patchday.dto.DashboardResponse;
import dev.patchday.service.DashboardService;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Produces;

/** One call that fills the whole dashboard. */
@Controller("/api/dashboard")
@Produces(MediaType.APPLICATION_JSON)
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Get("/summary")
    public DashboardResponse summary() {
        return dashboardService.summary();
    }
}
