package dev.patchday.controller;

import dev.patchday.dto.AssignmentRequest;
import dev.patchday.dto.AssignmentResponse;
import dev.patchday.dto.HostRequest;
import dev.patchday.dto.HostResponse;
import dev.patchday.service.HostService;
import dev.patchday.service.PatchAssignmentService;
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

import java.util.List;

/** Host inventory endpoints, including the patch list for a single host. */
@Controller("/api/hosts")
@Produces(MediaType.APPLICATION_JSON)
public class HostController {

    private final HostService hostService;
    private final PatchAssignmentService assignmentService;

    public HostController(HostService hostService, PatchAssignmentService assignmentService) {
        this.hostService = hostService;
        this.assignmentService = assignmentService;
    }

    @Get
    public List<HostResponse> list(@Nullable @QueryValue("q") String query,
                                   @Nullable @QueryValue("groupId") Long groupId) {
        return hostService.list(query, groupId);
    }

    @Get("/{id}")
    public HostResponse get(@PathVariable("id") Long id) {
        return hostService.get(id);
    }

    @Post
    @Status(HttpStatus.CREATED)
    @Consumes(MediaType.APPLICATION_JSON)
    public HostResponse create(@Nullable @Body HostRequest request) {
        return hostService.create(request);
    }

    @Put("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public HostResponse update(@PathVariable("id") Long id, @Nullable @Body HostRequest request) {
        return hostService.update(id, request);
    }

    @Delete("/{id}")
    @Status(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        hostService.delete(id);
    }

    @Get("/{id}/patches")
    public List<AssignmentResponse> patches(@PathVariable("id") Long id) {
        return assignmentService.listForHost(id);
    }

    @Post("/{id}/patches")
    @Status(HttpStatus.CREATED)
    @Consumes(MediaType.APPLICATION_JSON)
    public AssignmentResponse assign(@PathVariable("id") Long id, @Nullable @Body AssignmentRequest request) {
        return assignmentService.assign(id, request);
    }
}
