package dev.patchday.controller;

import dev.patchday.dto.AssignmentResponse;
import dev.patchday.dto.AssignmentStatusRequest;
import dev.patchday.service.PatchAssignmentService;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Consumes;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Delete;
import io.micronaut.http.annotation.Patch;
import io.micronaut.http.annotation.PathVariable;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.annotation.Status;

/** Flip a patch between PENDING and APPLIED, or remove it from a host. */
@Controller("/api/patch-assignments")
@Produces(MediaType.APPLICATION_JSON)
public class PatchAssignmentController {

    private final PatchAssignmentService assignmentService;

    public PatchAssignmentController(PatchAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @Patch("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public AssignmentResponse updateStatus(@PathVariable("id") Long id,
                                           @Nullable @Body AssignmentStatusRequest request) {
        return assignmentService.setStatus(id, request);
    }

    @Delete("/{id}")
    @Status(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        assignmentService.remove(id);
    }
}
