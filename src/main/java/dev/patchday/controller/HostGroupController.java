package dev.patchday.controller;

import dev.patchday.dto.HostGroupRequest;
import dev.patchday.dto.HostGroupResponse;
import dev.patchday.service.HostGroupService;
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
import io.micronaut.http.annotation.Status;

import java.util.List;

/** Host group management; deleting a group that still owns hosts answers 409. */
@Controller("/api/host-groups")
@Produces(MediaType.APPLICATION_JSON)
public class HostGroupController {

    private final HostGroupService hostGroupService;

    public HostGroupController(HostGroupService hostGroupService) {
        this.hostGroupService = hostGroupService;
    }

    @Get
    public List<HostGroupResponse> list() {
        return hostGroupService.list();
    }

    @Post
    @Status(HttpStatus.CREATED)
    @Consumes(MediaType.APPLICATION_JSON)
    public HostGroupResponse create(@Nullable @Body HostGroupRequest request) {
        return hostGroupService.create(request);
    }

    @Put("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public HostGroupResponse update(@PathVariable("id") Long id, @Nullable @Body HostGroupRequest request) {
        return hostGroupService.update(id, request);
    }

    @Delete("/{id}")
    @Status(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        hostGroupService.delete(id);
    }
}
