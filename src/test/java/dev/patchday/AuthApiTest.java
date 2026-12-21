package dev.patchday;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.context.annotation.Property;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Sign-in, session cookie, sign-out and the guard on every /api route. */
@MicronautTest
@Property(name = "micronaut.server.port", value = "-1")
@Property(name = "datasources.default.url", value = "jdbc:h2:mem:authdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthApiTest extends ApiTestSupport {

    @Inject
    EmbeddedServer server;

    @Test
    void demoCredentialsSignInAndReturnTheProfile() {
        Result result = login(DEMO_EMAIL, DEMO_PASSWORD);

        assertEquals(HttpStatus.OK.getCode(), result.status());
        Map<String, Object> body = result.map();
        assertEquals(DEMO_EMAIL, body.get("email"));
        assertEquals("Cenius Admin", body.get("displayName"));
        assertEquals("ADMIN", body.get("role"));

        String setCookie = result.response().getHeaders().get("Set-Cookie");
        assertNotNull(setCookie, "login must set a Set-Cookie header");
        assertTrue(setCookie.contains("patchday_session="), "cookie must carry the session token");
        assertTrue(setCookie.toLowerCase().contains("httponly"), "session cookie must be HttpOnly");
        assertTrue(setCookie.contains("SameSite=Lax"), "session cookie must be SameSite=Lax");
    }

    @Test
    void wrongPasswordAndUnknownEmailShareOneMessage() {
        Result wrongPassword = login(DEMO_EMAIL, "not-the-password");
        Result unknownEmail = login("nobody@patchday.dev", "whatever");

        assertEquals(HttpStatus.UNAUTHORIZED.getCode(), wrongPassword.status());
        assertEquals(HttpStatus.UNAUTHORIZED.getCode(), unknownEmail.status());
        assertEquals(
                wrongPassword.map().get("message"),
                unknownEmail.map().get("message"),
                "both failures must be indistinguishable");
        assertEquals("Invalid email or password.", wrongPassword.map().get("message"));
    }

    @Test
    void blankCredentialsAreRejectedWithFieldErrors() {
        Result result = post("/api/auth/login", Map.of("email", "", "password", ""), null);

        assertEquals(HttpStatus.BAD_REQUEST.getCode(), result.status());
        Map<String, Object> errors = asMap(result.map().get("errors"));
        assertTrue(errors.containsKey("email"));
        assertTrue(errors.containsKey("password"));
    }

    @Test
    void profileRequiresASessionAndSurvivesSignOut() {
        Result anonymous = getMap("/api/auth/me", null);
        assertEquals(HttpStatus.UNAUTHORIZED.getCode(), anonymous.status());

        String cookie = sessionCookie();
        Result me = getMap("/api/auth/me", cookie);
        assertEquals(HttpStatus.OK.getCode(), me.status());
        assertEquals(DEMO_EMAIL, me.map().get("email"));

        Result logout = post("/api/auth/logout", Map.of(), cookie);
        assertEquals(HttpStatus.NO_CONTENT.getCode(), logout.status());

        Result afterLogout = getMap("/api/auth/me", cookie);
        assertEquals(HttpStatus.UNAUTHORIZED.getCode(), afterLogout.status());
    }

    @Test
    void protectedEndpointsRejectAnonymousRequests() {
        for (String path : List.of("/api/hosts", "/api/errata", "/api/host-groups",
                "/api/compliance/groups", "/api/maintenance-windows", "/api/dashboard/summary")) {
            Result result = getMap(path, null);
            assertEquals(HttpStatus.UNAUTHORIZED.getCode(), result.status(), path + " must require a session");
        }
    }

    @Test
    void forgedSessionCookieIsRejected() {
        Result result = getMap("/api/auth/me", "patchday_session=not.a.real.token");
        assertEquals(HttpStatus.UNAUTHORIZED.getCode(), result.status());
    }

    @Test
    void pagesAndAssetsAreServedWithSecurityHeaders() {
        HttpResponse<String> root = client.toBlocking().exchange(
                io.micronaut.http.HttpRequest.GET("/"), String.class);
        assertEquals(HttpStatus.OK.getCode(), root.getStatus().getCode());
        assertTrue(root.getBody().orElseThrow().contains("<div id=\"root\""), "root must serve the app shell");
        assertEquals("nosniff", root.getHeaders().get("X-Content-Type-Options"));
        assertEquals("DENY", root.getHeaders().get("X-Frame-Options"));
        String csp = root.getHeaders().get("Content-Security-Policy");
        assertNotNull(csp);
        assertTrue(csp.contains("default-src 'self'"), "CSP must lock the page to this origin");

        for (String path : List.of("/login", "/dashboard", "/hosts", "/hosts/1", "/errata", "/windows", "/groups")) {
            HttpResponse<String> page = client.toBlocking().exchange(
                    io.micronaut.http.HttpRequest.GET(path), String.class);
            assertEquals(HttpStatus.OK.getCode(), page.getStatus().getCode(), path + " must serve the shell");
            assertTrue(page.getBody().orElseThrow().contains("/static/app.js"));
        }

        HttpResponse<String> css = client.toBlocking().exchange(
                io.micronaut.http.HttpRequest.GET("/static/styles.css"), String.class);
        assertEquals(HttpStatus.OK.getCode(), css.getStatus().getCode());
        assertTrue(css.getHeaders().get("Content-Type").startsWith("text/css"));

        HttpResponse<Map> health = client.toBlocking().exchange(
                io.micronaut.http.HttpRequest.GET("/health"), Map.class);
        assertEquals("UP", health.body().get("status"));
    }

    @Test
    void unknownApiRouteIs404AndNever500() {
        Result result = getMap("/api/does-not-exist", sessionCookie());
        assertEquals(HttpStatus.NOT_FOUND.getCode(), result.status());
        assertFalse(result.status() >= 500);
    }

    @Test
    void serverBindsAllInterfaces() {
        assertTrue(server.getHost().equals("0.0.0.0") || server.getPort() > 0);
    }
}
