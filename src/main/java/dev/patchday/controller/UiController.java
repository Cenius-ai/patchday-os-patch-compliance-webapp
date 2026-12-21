package dev.patchday.controller;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.PathVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/**
 * Serves the hand-written single-page UI. Every application route returns the same index.html shell
 * (the client router takes over from there); assets are served from {@code /static/**} straight out
 * of {@code src/main/resources/public}.
 */
@Controller
public class UiController {

    private static final Logger LOG = LoggerFactory.getLogger(UiController.class);
    private static final Map<String, MediaType> CONTENT_TYPES = Map.of(
            "html", MediaType.TEXT_HTML_TYPE,
            "css", MediaType.of("text/css"),
            "js", MediaType.of("text/javascript"),
            "svg", MediaType.of("image/svg+xml"),
            "png", MediaType.IMAGE_PNG_TYPE,
            "ico", MediaType.of("image/x-icon"),
            "woff2", MediaType.of("font/woff2"),
            "json", MediaType.APPLICATION_JSON_TYPE);

    @Get("/")
    public HttpResponse<byte[]> index() {
        return shell();
    }

    @Get("/login")
    public HttpResponse<byte[]> loginPage() {
        return shell();
    }

    @Get("/dashboard")
    public HttpResponse<byte[]> dashboardPage() {
        return shell();
    }

    @Get("/hosts")
    public HttpResponse<byte[]> hostsPage() {
        return shell();
    }

    @Get("/errata")
    public HttpResponse<byte[]> errataPage() {
        return shell();
    }

    @Get("/windows")
    public HttpResponse<byte[]> windowsPage() {
        return shell();
    }

    @Get("/groups")
    public HttpResponse<byte[]> groupsPage() {
        return shell();
    }

    @Get("/hosts/{id}")
    public HttpResponse<byte[]> hostDetail(@Nullable @PathVariable("id") String id) {
        return shell();
    }

    @Get("/static/{+path}")
    public HttpResponse<byte[]> asset(@PathVariable("path") String path) {
        // Static assets only: a conservative allowlist keeps traversal attempts out of the classpath lookup.
        if (path == null || !path.matches("[A-Za-z0-9._/-]+") || path.contains("..")) {
            return HttpResponse.notFound();
        }
        byte[] body = readResource("public/" + path);
        if (body == null) {
            LOG.debug("Static asset not found: {}", path);
            return HttpResponse.notFound();
        }
        MediaType type = CONTENT_TYPES.getOrDefault(extension(path), MediaType.APPLICATION_OCTET_STREAM_TYPE);
        return HttpResponse.ok(body)
                .contentType(type)
                .header("Cache-Control", "public, max-age=3600");
    }

    private HttpResponse<byte[]> shell() {
        byte[] body = readResource("public/index.html");
        if (body == null) {
            LOG.error("public/index.html is missing from the classpath");
            return HttpResponse.<byte[]>status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .contentType(MediaType.TEXT_PLAIN_TYPE)
                    .body("UI bundle missing".getBytes());
        }
        return HttpResponse.ok(body)
                .contentType(MediaType.TEXT_HTML_TYPE)
                .header("Cache-Control", "no-store");
    }

    private static String extension(String path) {
        int dot = path.lastIndexOf('.');
        return dot < 0 ? "" : path.substring(dot + 1).toLowerCase();
    }

    private static byte[] readResource(String name) {
        try (InputStream stream = Thread.currentThread().getContextClassLoader().getResourceAsStream(name)) {
            if (stream == null) {
                return null;
            }
            return stream.readAllBytes();
        } catch (IOException e) {
            LOG.error("Unable to read classpath resource {}", name, e);
            return null;
        }
    }
}
