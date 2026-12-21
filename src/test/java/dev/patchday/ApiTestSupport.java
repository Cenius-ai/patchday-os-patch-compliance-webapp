package dev.patchday;

import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.MutableHttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Shared plumbing for the API tests: a blocking client, hand-carried session cookies and a small
 * result holder so a non-2xx response is an assertion instead of a thrown exception.
 */
abstract class ApiTestSupport {

    static final String DEMO_EMAIL = "cenius@cenius.ai";
    static final String DEMO_PASSWORD = "cenius";

    private static final Argument<Map<String, Object>> OBJECT = Argument.mapOf(String.class, Object.class);
    private static final Argument<List<Map<String, Object>>> OBJECT_LIST = Argument.listOf(OBJECT);

    @Inject
    @Client("/")
    HttpClient client;

    record Result(int status, HttpResponse<?> response, Object body) {

        Map<String, Object> map() {
            return asMap(body);
        }

        List<Map<String, Object>> list() {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> value = (List<Map<String, Object>>) body;
            assertNotNull(value, "expected a JSON array body");
            return value;
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object value) {
        assertNotNull(value, "expected a JSON object body");
        return (Map<String, Object>) value;
    }

    Result login(String email, String password) {
        return post("/api/auth/login", Map.of("email", email, "password", password), null);
    }

    String sessionCookie() {
        Result result = login(DEMO_EMAIL, DEMO_PASSWORD);
        assertEquals(HttpStatus.OK.getCode(), result.status(), "demo sign-in must succeed");
        String setCookie = result.response().getHeaders().get("Set-Cookie");
        assertNotNull(setCookie, "login must set the session cookie");
        return setCookie.split(";", 2)[0];
    }

    Result getMap(String path, String cookie) {
        return send(cookie(HttpRequest.GET(path), cookie), OBJECT);
    }

    Result getList(String path, String cookie) {
        return send(cookie(HttpRequest.GET(path), cookie), OBJECT_LIST);
    }

    Result post(String path, Object body, String cookie) {
        HttpRequest<?> request = HttpRequest.POST(path, body).contentType(MediaType.APPLICATION_JSON);
        return send(cookie(request, cookie), OBJECT);
    }

    Result put(String path, Object body, String cookie) {
        HttpRequest<?> request = HttpRequest.PUT(path, body).contentType(MediaType.APPLICATION_JSON);
        return send(cookie(request, cookie), OBJECT);
    }

    Result patch(String path, Object body, String cookie) {
        HttpRequest<?> request = HttpRequest.PATCH(path, body).contentType(MediaType.APPLICATION_JSON);
        return send(cookie(request, cookie), OBJECT);
    }

    Result delete(String path, String cookie) {
        return send(cookie(HttpRequest.DELETE(path), cookie), OBJECT);
    }

    private HttpRequest<?> cookie(HttpRequest<?> request, String cookie) {
        if (cookie == null) {
            return request;
        }
        return ((MutableHttpRequest<?>) request).header("Cookie", cookie);
    }

    private Result send(HttpRequest<?> request, Argument<?> bodyType) {
        try {
            HttpResponse<?> response = client.toBlocking().exchange(request, bodyType);
            return new Result(response.getStatus().getCode(), response, response.body());
        } catch (HttpClientResponseException e) {
            Object body = e.getResponse().getBody(bodyType).orElse(null);
            return new Result(e.getStatus().getCode(), e.getResponse(), body);
        }
    }
}
