package dev.patchday.controller;

import dev.patchday.dto.MaintenanceWindowRequest;
import dev.patchday.dto.MaintenanceWindowResponse;
import dev.patchday.service.MaintenanceWindowService;
import dev.patchday.service.RequestParsers;
import dev.patchday.error.FieldErrors;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Consumes;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Delete;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.PathVariable;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.annotation.Put;
import io.micronaut.http.annotation.QueryValue;
import io.micronaut.http.annotation.Status;

import java.time.LocalDateTime;
import java.util.List;

/** Maintenance windows, plus the overlap probe the form uses before saving. */
@Controller("/api/maintenance-windows")
@Produces(MediaType.APPLICATION_JSON)
public class MaintenanceWindowController {

    private final MaintenanceWindowService windowService;

    public MaintenanceWindowController(MaintenanceWindowService windowService) {
        this.windowService = windowService;
    }

    @Get
    public List<MaintenanceWindowResponse> list() {
        return windowService.list();
    }

    @Get("/overlaps")
    public List<MaintenanceWindowResponse> overlaps(@Nullable @QueryValue("hostGroupId") Long hostGroupId,
                                                    @Nullable @QueryValue("startsAt") String startsAt,
                                                    @Nullable @QueryValue("endsAt") String endsAt,
                                                    @Nullable @QueryValue("excludeId") Long excludeId) {
        FieldErrors errors = new FieldErrors();
        LocalDateTime start = RequestParsers.localDateTime(startsAt, "startsAt", errors);
        LocalDateTime end = RequestParsers.localDateTime(endsAt, "endsAt", errors);
        if (errors.hasErrors()) {
            return List.of();
        }
        return windowService.overlapping(hostGroupId, start, end, excludeId);
    }

    @Post
    @Status(HttpStatus.CREATED)
    @Consumes(MediaType.APPLICATION_JSON)
    public MaintenanceWindowResponse create(@Nullable @Body MaintenanceWindowRequest request) {
        return windowService.create(request);
    }

    @Put("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public MaintenanceWindowResponse update(@PathVariable("id") Long id,
                                            @Nullable @Body MaintenanceWindowRequest request) {
        return windowService.update(id, request);
    }

    @Delete("/{id}")
    @Status(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        windowService.delete(id);
    }
}
