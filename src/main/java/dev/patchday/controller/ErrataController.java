package dev.patchday.controller;

import dev.patchday.dto.ErrataRequest;
import dev.patchday.dto.ErrataResponse;
import dev.patchday.service.ErrataService;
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

/** The erratum catalogue, filterable by severity. */
@Controller("/api/errata")
@Produces(MediaType.APPLICATION_JSON)
public class ErrataController {

    private final ErrataService errataService;

    public ErrataController(ErrataService errataService) {
        this.errataService = errataService;
    }

    @Get
    public List<ErrataResponse> list(@Nullable @QueryValue("severity") String severity) {
        return errataService.list(severity);
    }

    @Get("/{id}")
    public ErrataResponse get(@PathVariable("id") Long id) {
        return errataService.get(id);
    }

    @Post
    @Status(HttpStatus.CREATED)
    @Consumes(MediaType.APPLICATION_JSON)
    public ErrataResponse create(@Nullable @Body ErrataRequest request) {
        return errataService.create(request);
    }

    @Put("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public ErrataResponse update(@PathVariable("id") Long id, @Nullable @Body ErrataRequest request) {
        return errataService.update(id, request);
    }

    @Delete("/{id}")
    @Status(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        errataService.delete(id);
    }
}
