package dev.larava.http.middleware;

import dev.larava.http.Middleware;
import dev.larava.http.Request;
import dev.larava.http.Response;
import dev.larava.http.Session;
import dev.larava.http.SessionStore;

/**
 * Attaches a cookie-backed {@link Session} to every web request.
 */
public final class SessionMiddleware implements Middleware {

    private static final String COOKIE_NAME = "larava_session";
    private final SessionStore store;
    private final int maxAgeSeconds;

    public SessionMiddleware(SessionStore store) {
        this(store, 7200);
    }

    public SessionMiddleware(SessionStore store, int maxAgeSeconds) {
        this.store = store;
        this.maxAgeSeconds = maxAgeSeconds;
    }

    @Override
    public Response handle(Request request, Next next) throws Exception {
        String existingId = request.cookie(COOKIE_NAME);
        Session session = existingId != null
                ? store.find(existingId).orElseGet(Session::create)
                : Session.create();
        request.setSession(session);

        Response response = next.next(request);
        store.save(session);
        response.cookie(COOKIE_NAME, session.id(), maxAgeSeconds, true);
        return response;
    }
}
