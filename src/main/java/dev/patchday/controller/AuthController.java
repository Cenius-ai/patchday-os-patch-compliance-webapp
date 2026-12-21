package dev.patchday.controller;

import dev.patchday.dto.LoginRequest;
import dev.patchday.dto.UserResponse;
import dev.patchday.error.ApiException;
import dev.patchday.security.ApiAuthFilter;
import dev.patchday.security.JwtService;
import dev.patchday.security.SessionRevocationList;
import dev.patchday.security.SessionUser;
import dev.patchday.service.AuthService;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Consumes;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.annotation.Status;
import io.micronaut.http.cookie.Cookie;
import io.micronaut.http.cookie.SameSite;

import java.net.InetSocketAddress;
import java.time.Duration;

/** Sign in, sign out and "who am I" for the HttpOnly cookie session. */
@Controller("/api/auth")
@Produces(MediaType.APPLICATION_JSON)
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;
    private final SessionRevocationList revocationList;

    public AuthController(AuthService authService, JwtService jwtService, SessionRevocationList revocationList) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.revocationList = revocationList;
    }

    @Post("/login")
    @Consumes(MediaType.APPLICATION_JSON)
    public HttpResponse<UserResponse> login(@Nullable @Body LoginRequest request, HttpRequest<?> httpRequest) {
        AuthService.LoginResult result = authService.login(request, clientKey(httpRequest));
        Cookie cookie = Cookie.of(jwtService.cookieName(), result.token())
                .httpOnly(true)
                .sameSite(SameSite.Lax)
                .path("/")
                .maxAge(jwtService.ttl())
                .secure(jwtService.cookieSecure());
        return HttpResponse.ok(result.user()).cookie(cookie);
    }

    @Get("/me")
    public UserResponse me(HttpRequest<?> request) {
        return authService.profile(session(request).id());
    }

    @Post("/logout")
    @Status(HttpStatus.NO_CONTENT)
    public HttpResponse<Void> logout(HttpRequest<?> request) {
        request.getCookies().findCookie(jwtService.cookieName())
                .ifPresent(cookie -> revocationList.revoke(cookie.getValue(),
                        java.time.Instant.now().plus(jwtService.ttl())));
        Cookie expired = Cookie.of(jwtService.cookieName(), "")
                .httpOnly(true)
                .sameSite(SameSite.Lax)
                .path("/")
                .maxAge(Duration.ZERO)
                .secure(jwtService.cookieSecure());
        return HttpResponse.<Void>noContent().cookie(expired);
    }

    static SessionUser session(HttpRequest<?> request) {
        return request.getAttribute(ApiAuthFilter.SESSION_ATTRIBUTE, SessionUser.class)
                .orElseThrow(() -> ApiException.unauthorized("Authentication required. Please sign in."));
    }

    private static String clientKey(HttpRequest<?> request) {
        InetSocketAddress address = request.getRemoteAddress();
        if (address == null || address.getAddress() == null) {
            return "unknown";
        }
        return address.getAddress().getHostAddress();
    }
}
