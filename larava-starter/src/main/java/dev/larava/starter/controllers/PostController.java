package dev.larava.starter.controllers;

import dev.larava.auth.AuthMiddleware;
import dev.larava.auth.Authenticatable;
import dev.larava.auth.Gate;
import dev.larava.cache.CacheStore;
import dev.larava.db.Page;
import dev.larava.http.HttpException;
import dev.larava.http.Request;
import dev.larava.http.Response;
import dev.larava.starter.models.Post;
import dev.larava.starter.models.PostRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PostController {

    private final PostRepository posts;
    private final Gate gate;
    private final CacheStore cache;

    public PostController(PostRepository posts, Gate gate, CacheStore cache) {
        this.posts = posts;
        this.gate = gate;
        this.cache = cache;
    }

    public Response index(Request request) {
        int page = request.queryInt("page", 1);
        int perPage = Math.min(50, request.queryInt("per_page", 10));
        Page<Post> result = posts.paginate(page, perPage);
        return Response.ok(result);
    }

    public Response show(Request request) {
        long id = request.paramLong("id");
        Post post = cache.remember("post:" + id, Duration.ofMinutes(5), Post.class, () ->
                posts.find(id).orElseThrow(() -> HttpException.notFound("Post not found: " + id)));
        return Response.ok(Map.of("data", post));
    }

    public Response store(Request request) {
        Authenticatable user = AuthMiddleware.requireUser(request);
        Map<String, Object> data = request.validate(Map.of(
                "title", "required|string|min:3|max:160",
                "body", "required|string|min:5"
        ));

        String now = Instant.now().toString();
        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("user_id", Long.parseLong(user.authId()));
        attrs.put("title", data.get("title"));
        attrs.put("body", data.get("body"));
        attrs.put("published", 1);
        attrs.put("created_at", now);
        attrs.put("updated_at", now);

        long id = posts.create(attrs);
        Post created = posts.findOrFail(id);
        return Response.created(Map.of("data", created));
    }

    public Response update(Request request) {
        Authenticatable user = AuthMiddleware.requireUser(request);
        long id = request.paramLong("id");
        Post existing = posts.find(id).orElseThrow(() -> HttpException.notFound("Post not found: " + id));
        gate.authorize(user, "manage-post", existing);

        Map<String, Object> data = request.validate(Map.of(
                "title", "required|string|min:3|max:160",
                "body", "required|string|min:5"
        ));

        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("title", data.get("title"));
        attrs.put("body", data.get("body"));
        attrs.put("updated_at", Instant.now().toString());
        posts.updateById(id, attrs);
        cache.forget("post:" + id);

        return Response.ok(Map.of("data", posts.findOrFail(id)));
    }

    public Response destroy(Request request) {
        Authenticatable user = AuthMiddleware.requireUser(request);
        long id = request.paramLong("id");
        Post existing = posts.find(id).orElseThrow(() -> HttpException.notFound("Post not found: " + id));
        gate.authorize(user, "manage-post", existing);

        posts.deleteById(id);
        cache.forget("post:" + id);
        return Response.noContent();
    }
}
