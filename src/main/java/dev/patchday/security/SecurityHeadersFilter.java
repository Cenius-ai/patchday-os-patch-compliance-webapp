package dev.patchday.security;

import io.micronaut.core.async.publisher.Publishers;
import io.micronaut.http.MutableHttpResponse;
import io.micronaut.http.annotation.Filter;
import io.micronaut.http.filter.HttpServerFilter;
import io.micronaut.http.filter.ServerFilterChain;
import io.micronaut.http.filter.ServerFilterPhase;
import org.reactivestreams.Publisher;

/**
 * Adds the security response headers every response needs. All JavaScript ships as external
 * ES modules from this origin, so {@code script-src 'self'} is enough — no inline script exists.
 */
@Filter("/**")
public class SecurityHeadersFilter implements HttpServerFilter {

    private static final String CSP = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self' 'unsafe-inline'",
            "img-src 'self' data:",
            "font-src 'self'",
            "connect-src 'self'",
            "form-action 'self'",
            "base-uri 'self'",
            "frame-ancestors 'none'",
            "object-src 'none'");

    @Override
    public Publisher<MutableHttpResponse<?>> doFilter(io.micronaut.http.HttpRequest<?> request,
                                                      ServerFilterChain chain) {
        return Publishers.map(chain.proceed(request), response -> {
            response.getHeaders().set("Content-Security-Policy", CSP);
            response.getHeaders().set("X-Content-Type-Options", "nosniff");
            response.getHeaders().set("X-Frame-Options", "DENY");
            response.getHeaders().set("Referrer-Policy", "strict-origin-when-cross-origin");
            response.getHeaders().set("Permissions-Policy", "geolocation=(), microphone=(), camera=()");
            return response;
        });
    }

    @Override
    public int getOrder() {
        return ServerFilterPhase.SECURITY.order();
    }
}
