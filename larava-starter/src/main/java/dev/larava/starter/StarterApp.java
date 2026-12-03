package dev.larava.starter;

import dev.larava.auth.AuthMiddleware;
import dev.larava.auth.Gate;
import dev.larava.auth.JwtTokenManager;
import dev.larava.cache.CacheStore;
import dev.larava.cache.MemoryCacheStore;
import dev.larava.cli.Artisan;
import dev.larava.core.Application;
import dev.larava.db.Database;
import dev.larava.db.Migrator;
import dev.larava.http.LaravaServer;
import dev.larava.http.MemorySessionStore;
import dev.larava.http.Router;
import dev.larava.http.SessionStore;
import dev.larava.http.middleware.CorsMiddleware;
import dev.larava.mail.LogMailer;
import dev.larava.mail.Mailer;
import dev.larava.queue.Queue;
import dev.larava.queue.VirtualThreadQueue;
import dev.larava.starter.controllers.AuthController;
import dev.larava.starter.controllers.PostController;
import dev.larava.starter.migrations.CreatePostsTable;
import dev.larava.starter.migrations.CreateUsersTable;
import dev.larava.starter.models.Post;
import dev.larava.starter.models.PostRepository;
import dev.larava.starter.models.UserRepository;
import dev.larava.starter.routes.ApiRoutes;
import dev.larava.starter.routes.WebRoutes;
import dev.larava.view.BladeEngine;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Explicit composition root for the Larava Starter Application.
 * Supports both running the Virtual-Thread HTTP server ({@code serve}) and Artisan CLI commands.
 */
public final class StarterApp implements AutoCloseable {

    private final Application app;
    private final Database db;
    private final Migrator migrator;
    private final Router router;
    private final Queue queue;
    private final Mailer mailer;
    private final Artisan artisan;

    public StarterApp(Database db, Queue queue, Mailer mailer) {
        this.app = Application.create();
        this.db = db;
        this.queue = queue;
        this.mailer = mailer;

        this.migrator = new Migrator(db).registerAll(List.of(
                new CreateUsersTable(),
                new CreatePostsTable()
        ));

        CacheStore cache = new MemoryCacheStore();
        SessionStore sessionStore = new MemorySessionStore();
        BladeEngine blade = new BladeEngine();
        String jwtSecret = app.env().get("APP_KEY", "larava-default-dev-secret-key-2026");
        JwtTokenManager jwt = new JwtTokenManager(jwtSecret);

        UserRepository users = new UserRepository(db);
        PostRepository posts = new PostRepository(db);

        Gate gate = new Gate();
        gate.define("manage-post", (user, resource) -> {
            if (user.roles().contains("admin")) return true;
            if (resource instanceof Post post) {
                return user.authId().equals(String.valueOf(post.userId()));
            }
            return false;
        });

        AuthMiddleware authMiddleware = new AuthMiddleware(jwt, id -> {
            try {
                return users.find(Long.parseLong(id));
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        });

        AuthController authController = new AuthController(users, jwt, queue, mailer);
        PostController postController = new PostController(posts, gate, cache);

        this.router = new Router();
        this.router.use(new CorsMiddleware());
        WebRoutes.register(router, blade, sessionStore, posts);
        ApiRoutes.register(router, authController, postController, authMiddleware);

        this.artisan = Artisan.create(Path.of("").toAbsolutePath(), "dev.larava.starter")
                .withRouter(router)
                .withMigrator(migrator);

        this.app.onShutdown(db);
        this.app.onShutdown(queue);
        this.app.boot();
    }

    public Router router() { return router; }
    public Migrator migrator() { return migrator; }
    public Artisan artisan() { return artisan; }
    public Database database() { return db; }
    public Mailer mailer() { return mailer; }

    public LaravaServer serve(int port) {
        return new LaravaServer(router, "0.0.0.0", port).start();
    }

    @Override
    public void close() {
        app.close();
    }

    public static void main(String[] args) throws Exception {
        String dbUrl = System.getenv().getOrDefault("DB_URL", "jdbc:sqlite:larava.db");
        try (StarterApp starter = new StarterApp(Database.connect(dbUrl, "", ""), new VirtualThreadQueue(), new LogMailer())) {
            if (args.length > 0 && !"serve".equals(args[0])) {
                int exit = starter.artisan().run(System.out, args);
                if (exit != 0) {
                    System.exit(exit);
                }
                return;
            }
            starter.migrator().migrate();
            int port = Integer.parseInt(System.getenv().getOrDefault("APP_PORT", "8080"));
            LaravaServer server = starter.serve(port);
            Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
            Thread.currentThread().join();
        }
    }
}
