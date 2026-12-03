package dev.larava.http.middleware;

import dev.larava.cache.RateLimiter;
import dev.larava.http.HttpException;
import dev.larava.http.Middleware;
import dev.larava.http.Request;
import dev.larava.http.Response;

import java.time.Duration;

/**
 * Throttles incoming requests per client IP using {@link RateLimiter}.
 */
public final class RateLimitMiddleware implements Middleware {

    private final RateLimiter limiter;
    private final int maxAttempts;
    private final Duration decay;

    public RateLimitMiddleware(RateLimiter limiter, int maxAttempts, Duration decay) {
        this.limiter = limiter;
        this.maxAttempts = maxAttempts;
        this.decay = decay;
    }

    @Override
    public Response handle(Request request, Next next) throws Exception {
        String key = request.remoteAddress() + ":" + request.path();
        if (limiter.tooManyAttempts(key, maxAttempts)) {
            throw HttpException.tooManyRequests("Too many requests. Please slow down.");
        }
        limiter.hit(key, decay);
        Response response = next.next(request);
        response.header("X-RateLimit-Limit", String.valueOf(maxAttempts));
        response.header("X-RateLimit-Remaining", String.valueOf(limiter.remaining(key, maxAttempts)));
        return response;
    }
}
