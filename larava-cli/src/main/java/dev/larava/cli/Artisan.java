package dev.larava.cli;

import dev.larava.auth.Crypt;
import dev.larava.db.Migrator;
import dev.larava.http.Route;
import dev.larava.http.Router;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Laravel Artisan-inspired CLI runner providing scaffolding, migration management,
 * route inspection, and key generation.
 */
public final class Artisan {

    private final Map<String, Command> commands = new LinkedHashMap<>();
    private final Path projectRoot;
    private final String basePackage;

    public Artisan(Path projectRoot, String basePackage) {
        this.projectRoot = projectRoot;
        this.basePackage = basePackage;
        registerBuiltins();
    }

    public static Artisan create(Path projectRoot, String basePackage) {
        return new Artisan(projectRoot, basePackage);
    }

    public Artisan withRouter(Router router) {
        register(new Command() {
            @Override
            public String name() { return "route:list"; }

            @Override
            public String description() { return "List all registered HTTP routes"; }

            @Override
            public int execute(List<String> args, PrintStream out) {
                out.printf("%-8s %-32s %-24s %s%n", "METHOD", "URI", "NAME", "MIDDLEWARE");
                out.println("-".repeat(78));
                for (Route route : router.routes()) {
                    out.printf("%-8s %-32s %-24s %d%n",
                            route.method(),
                            route.uri(),
                            route.name() == null ? "-" : route.name(),
                            route.middlewares().size());
                }
                return 0;
            }
        });
        return this;
    }

    public Artisan withMigrator(Migrator migrator) {
        register(new Command() {
            @Override
            public String name() { return "migrate"; }

            @Override
            public String description() { return "Run pending database migrations"; }

            @Override
            public int execute(List<String> args, PrintStream out) {
                List<String> ran = migrator.migrate();
                if (ran.isEmpty()) {
                    out.println("Nothing to migrate.");
                } else {
                    ran.forEach(m -> out.println("Migrated: " + m));
                }
                return 0;
            }
        });

        register(new Command() {
            @Override
            public String name() { return "migrate:rollback"; }

            @Override
            public String description() { return "Rollback the last database migration batch"; }

            @Override
            public int execute(List<String> args, PrintStream out) {
                List<String> rolled = migrator.rollback();
                if (rolled.isEmpty()) {
                    out.println("Nothing to rollback.");
                } else {
                    rolled.forEach(m -> out.println("Rolled back: " + m));
                }
                return 0;
            }
        });

        register(new Command() {
            @Override
            public String name() { return "migrate:status"; }

            @Override
            public String description() { return "Show the status of each migration"; }

            @Override
            public int execute(List<String> args, PrintStream out) {
                migrator.status().forEach((name, ran) ->
                        out.printf("[%s] %s%n", ran ? "Ran" : "Pending", name));
                return 0;
            }
        });
        return this;
    }

    public Artisan register(Command command) {
        commands.put(command.name(), command);
        return this;
    }

    public int run(PrintStream out, String... args) {
        if (args == null || args.length == 0 || "list".equals(args[0]) || "--help".equals(args[0])) {
            printList(out);
            return 0;
        }
        String cmdName = args[0];
        Command cmd = commands.get(cmdName);
        if (cmd == null) {
            out.println("Command not found: " + cmdName);
            printList(out);
            return 1;
        }
        try {
            List<String> rest = Arrays.asList(args).subList(1, args.length);
            return cmd.execute(rest, out);
        } catch (Exception e) {
            out.println("Error executing '" + cmdName + "': " + e.getMessage());
            return 1;
        }
    }

    private void printList(PrintStream out) {
        out.println("Larava Artisan CLI (Java 21)");
        out.println("Available commands:");
        commands.values().forEach(c -> out.printf("  %-22s %s%n", c.name(), c.description()));
    }

    private void registerBuiltins() {
        register(new Command() {
            @Override
            public String name() { return "key:generate"; }

            @Override
            public String description() { return "Generate a secure 256-bit APP_KEY"; }

            @Override
            public int execute(List<String> args, PrintStream out) {
                out.println("APP_KEY=" + Crypt.generateKey());
                return 0;
            }
        });

        register(new Command() {
            @Override
            public String name() { return "make:controller"; }

            @Override
            public String description() { return "Create a new HTTP controller class"; }

            @Override
            public int execute(List<String> args, PrintStream out) throws IOException {
                if (args.isEmpty()) {
                    out.println("Usage: make:controller <ControllerName>");
                    return 1;
                }
                String name = args.getFirst();
                String content = """
                        package %s.controllers;

                        import dev.larava.http.Request;
                        import dev.larava.http.Response;

                        import java.util.Map;

                        public final class %s {

                            public Response index(Request request) {
                                return Response.ok(Map.of("controller", "%s"));
                            }
                        }
                        """.formatted(basePackage, name, name);
                Path file = writeJavaFile("controllers", name + ".java", content);
                out.println("Controller created: " + file);
                return 0;
            }
        });

        register(new Command() {
            @Override
            public String name() { return "make:model"; }

            @Override
            public String description() { return "Create a new typed Model record"; }

            @Override
            public int execute(List<String> args, PrintStream out) throws IOException {
                if (args.isEmpty()) {
                    out.println("Usage: make:model <ModelName>");
                    return 1;
                }
                String name = args.getFirst();
                String content = """
                        package %s.models;

                        public record %s(Long id, String name, String createdAt) {}
                        """.formatted(basePackage, name);
                Path file = writeJavaFile("models", name + ".java", content);
                out.println("Model created: " + file);
                return 0;
            }
        });

        register(new Command() {
            @Override
            public String name() { return "make:middleware"; }

            @Override
            public String description() { return "Create a new HTTP middleware class"; }

            @Override
            public int execute(List<String> args, PrintStream out) throws IOException {
                if (args.isEmpty()) {
                    out.println("Usage: make:middleware <MiddlewareName>");
                    return 1;
                }
                String name = args.getFirst();
                String content = """
                        package %s.middleware;

                        import dev.larava.http.Middleware;
                        import dev.larava.http.Request;
                        import dev.larava.http.Response;

                        public final class %s implements Middleware {

                            @Override
                            public Response handle(Request request, Next next) throws Exception {
                                return next.next(request);
                            }
                        }
                        """.formatted(basePackage, name);
                Path file = writeJavaFile("middleware", name + ".java", content);
                out.println("Middleware created: " + file);
                return 0;
            }
        });

        register(new Command() {
            @Override
            public String name() { return "make:job"; }

            @Override
            public String description() { return "Create a new background Queue Job class"; }

            @Override
            public int execute(List<String> args, PrintStream out) throws IOException {
                if (args.isEmpty()) {
                    out.println("Usage: make:job <JobName>");
                    return 1;
                }
                String name = args.getFirst();
                String content = """
                        package %s.jobs;

                        import dev.larava.queue.Job;

                        public final class %s implements Job {

                            @Override
                            public void handle() {
                                // Execute background work on a Java 21 Virtual Thread
                            }
                        }
                        """.formatted(basePackage, name);
                Path file = writeJavaFile("jobs", name + ".java", content);
                out.println("Job created: " + file);
                return 0;
            }
        });

        register(new Command() {
            @Override
            public String name() { return "make:migration"; }

            @Override
            public String description() { return "Create a new database migration class"; }

            @Override
            public int execute(List<String> args, PrintStream out) throws IOException {
                if (args.isEmpty()) {
                    out.println("Usage: make:migration <MigrationClassName>");
                    return 1;
                }
                String name = args.getFirst();
                String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy_MM_dd_HHmmss"));
                String migrationId = stamp + "_" + name.toLowerCase();
                String content = """
                        package %s.migrations;

                        import dev.larava.db.Migration;
                        import dev.larava.db.Schema;

                        public final class %s implements Migration {

                            @Override
                            public String name() {
                                return "%s";
                            }

                            @Override
                            public void up(Schema schema) {
                                // schema.create("items", table -> { table.id(); table.timestamps(); });
                            }

                            @Override
                            public void down(Schema schema) {
                                // schema.dropIfExists("items");
                            }
                        }
                        """.formatted(basePackage, name, migrationId);
                Path file = writeJavaFile("migrations", name + ".java", content);
                out.println("Migration created: " + file);
                return 0;
            }
        });
    }

    private Path writeJavaFile(String subPackage, String fileName, String content) throws IOException {
        Path packageDir = projectRoot.resolve("src/main/java")
                .resolve(basePackage.replace('.', '/'))
                .resolve(subPackage);
        Files.createDirectories(packageDir);
        Path target = packageDir.resolve(fileName);
        Files.writeString(target, content, StandardCharsets.UTF_8);
        return target;
    }
}
