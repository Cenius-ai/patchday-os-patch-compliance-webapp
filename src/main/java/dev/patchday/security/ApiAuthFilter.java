package dev.patchday.security;

import dev.patchday.error.ErrorResponse;
import io.micronaut.core.async.publisher.Publishers;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.MutableHttpResponse;
import io.micronaut.http.annotation.Filter;
import io.micronaut.http.cookie.Cookie;
import io.micronaut.http.filter.HttpServerFilter;
import io.micronaut.http.filter.ServerFilterChain;
import org.reactivestreams.Publisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * Gate in front of every {@code /api/**} endpoint: a request without a valid session cookie is
 * answered with 401, except for sign-in itself and the health probe.
 */
@Filter("/api/**")
public class ApiAuthFilter implements HttpServerFilter {

    public static final String SESSION_ATTRIBUTE = "patchday.session";

    private static final Logger LOG = LoggerFactory.getLogger(ApiAuthFilter.class);

    private final JwtService jwtService;
    private final SessionRevocationList revocationList;

    public ApiAuthFilter(JwtService jwtService, SessionRevocationList revocationList) {
        this.jwtService = jwtService;
        this.revocationList = revocationList;
    }

    @Override
    public Publisher<MutableHttpResponse<?>> doFilter(io.micronaut.http.HttpRequest<?> request,
                                                      ServerFilterChain chain) {
        String path = request.getPath();
        if (isPublic(path, request.getMethod())) {
            return chain.proceed(request);
        }
        Optional<Cookie> cookie = request.getCookies().findCookie(jwtService.cookieName());
        Optional<String> token = cookie.map(Cookie::getValue);
        Optional<SessionUser> session = token
                .filter(value -> !revocationList.isRevoked(value))
                .flatMap(jwtService::verify);
        if (session.isEmpty()) {
            LOG.debug("Rejecting unauthenticated {} {}", request.getMethod(), path);
            MutableHttpResponse<?> unauthorized = HttpResponse.status(HttpStatus.UNAUTHORIZED)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ErrorResponse("Authentication required. Please sign in."));
            return Publishers.just(unauthorized);
        }
        request.setAttribute(SESSION_ATTRIBUTE, session.get());
        return chain.proceed(request);
    }

    private boolean isPublic(String path, HttpMethod method) {
        if (HttpMethod.POST.equals(method) && "/api/auth/login".equals(path)) {
            return true;
        }
        return "/api/health".equals(path);
    }
}
