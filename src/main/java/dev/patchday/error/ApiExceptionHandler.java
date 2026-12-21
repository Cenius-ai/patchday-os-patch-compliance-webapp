package dev.patchday.error;

import io.micronaut.context.annotation.Requires;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Turns {@link ApiException} into the JSON error envelope with its intended status code. */
@Produces(MediaType.APPLICATION_JSON)
@Singleton
@Requires(classes = {ExceptionHandler.class, io.micronaut.http.server.exceptions.HttpServerException.class})
public class ApiExceptionHandler implements ExceptionHandler<ApiException, HttpResponse<ErrorResponse>> {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @Override
    public HttpResponse<ErrorResponse> handle(HttpRequest request, ApiException exception) {
        if (exception.getStatus().getCode() >= 500) {
            LOG.error("API failure on {} {}", request.getMethod(), request.getPath(), exception);
        }
        return HttpResponse.<ErrorResponse>status(exception.getStatus())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse(exception.getMessage(), exception.getErrors()));
    }
}
