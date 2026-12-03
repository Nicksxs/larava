# AGENTS.md — AI Coding Guide for Larava

This repository is **Larava**, a Laravel-inspired full-stack web framework for **Java 21+**.

## Core Architectural Rules

1. **Java 21+ & Virtual Threads**: Prefer Java 21 features (`record`, pattern matching, switch expressions, `Executors.newVirtualThreadPerTaskExecutor()`).
2. **Zero Reflection / Classpath Scanning**: Wire dependencies explicitly in a composition root (like `StarterApp.java`) or register them into `dev.larava.core.Container`. Never introduce annotation-driven magic or Spring dependencies.
3. **Web vs API Route Separation**:
   - Browser-facing routes live in `routes/WebRoutes.java` via `router.web(...)`.
   - Stateless JSON API routes live in `routes/ApiRoutes.java` via `router.api(...)`.
4. **Validation First**: Always validate user input using `request.validate(Map.of(...))`. `ValidationException` is automatically rendered as HTTP `422` JSON by `ExceptionHandler`.
5. **Parameterized SQL Only**: Always use `Database` / `QueryBuilder` / `ModelRepository<T>` with `?` bindings. Never concatenate untrusted strings into SQL.
6. **Authorization via `Gate`**: Check resource ownership and roles using `gate.authorize(user, ability, resource)` before mutating resources.
7. **Fast In-Process Tests**: Write integration tests using `dev.larava.testing.TestClient`, `Database.sqliteMemory()`, `SyncQueue`, and `ArrayMailer` before adding live socket tests.

## Build & Verify

```bash
mvn clean test
```
