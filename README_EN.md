# Larava — Laravel for Java 21+

[![Java 21+](https://img.shields.io/badge/Java-21%2B-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Virtual Threads](https://img.shields.io/badge/Concurrency-Virtual%20Threads-blue.svg)](https://openjdk.org/jeps/444)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](./LICENSE)

[Website](https://nicksxs.github.io/larava/) · [中文文档](./README.md)

**Larava** is a batteries-included, Laravel-inspired full-stack web framework built from the ground up for **Java 21+** and **Virtual Threads**.

Inspired by **Laravel PHP**, **Laravel Rust** (`Tokio + Axum`), and **Laravel Go** (`net/http + goroutines`), Larava runs directly on the JDK's built-in `HttpServer` and Java 21 Virtual Threads—bringing Laravel's expressive developer experience to the JVM with zero Spring boilerplate, zero reflection magic, and instant startup.

## Features

- **Virtual-Thread HTTP Engine (`larava-http`)**: Built on `com.sun.net.httpserver.HttpServer` + `Executors.newVirtualThreadPerTaskExecutor()`, expressive `Router` with `web()`/`api()` route groups, path parameters, named routes, onion middleware pipeline, CORS, Sessions, Rate Limiting, and structured `ExceptionHandler`.
- **Expressive Validation (`larava-validation`)**: Pipe-delimited Laravel rules (`required|email|min:6|confirmed|between:1,100|in:...`) plus custom lambdas, automatically returning HTTP `422` JSON payloads.
- **Database, Migrations & Repositories (`larava-db`)**: Parameterized Fluent `QueryBuilder`, `Page<T>` pagination, JDBC transactions, `Schema` & `Blueprint` DDL builder, batch-tracked reversible `Migrator`, and typed `ModelRepository<T>` for Java 21 `record`s.
- **Auth & Security (`larava-auth`)**: PBKDF2WithHmacSHA256 `Hash`, AES-256-GCM `Crypt`, zero-dependency HS256 `JwtTokenManager`, `AuthMiddleware`, and `Gate` RBAC policies.
- **Queues & Cron Scheduler (`larava-queue`)**: Virtual-thread asynchronous `Queue` with retries, backoff, and failed-job tracking, plus a 5-field Cron `Scheduler`.
- **Blade Views & Inertia.js (`larava-view`)**: Lightweight `BladeEngine` (`@extends`, `@section`, `@yield`, `@if`, `@foreach`, `{{ escaped }}`, `{!! raw !!}`) and built-in `Inertia.js` protocol helper.
- **Cache, Mail, Testing & Artisan CLI**: `MemoryCacheStore`/`FileCacheStore`, `LogMailer`/`ArrayMailer`, in-process `TestClient`/`TestResponse` assertions, and `Artisan` CLI scaffolding (`make:*`, `migrate*`, `route:list`, `key:generate`).
- **AI-Agent Ready**: Ships with [`AGENTS.md`](./AGENTS.md) so AI coding assistants understand every convention immediately.

## Quickstart

Requires **JDK 21+** and **Maven 3.9+**.

```bash
mvn clean test
```

See `larava-starter` for a complete runnable application demonstrating authentication, JWT, async welcome emails, CRUD with `Gate` ownership authorization, Blade templates, and Inertia.js.

## License

MIT License — see [LICENSE](./LICENSE).
