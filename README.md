# Larava — Laravel for Java 21+

[![Java 21+](https://img.shields.io/badge/Java-21%2B-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Virtual Threads](https://img.shields.io/badge/Concurrency-Virtual%20Threads-blue.svg)](https://openjdk.org/jeps/444)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](./LICENSE)

[官网简介](https://nicksxs.github.io/larava/) · [English Documentation](./README_EN.md)

**Larava** 是面向 **Java 21+** 的全栈、开箱即用（Batteries-Included）Web 框架，灵感来自 **Laravel PHP**、**Laravel Rust** 与 **Laravel Go**。

正如 Laravel Rust 基于 `Tokio + Axum`、Laravel Go 基于 `net/http + Goroutines`，**Larava 直接构建在 JDK 原生 HTTP Server 与 Java 21 Virtual Threads（虚拟线程）之上**——告别繁重的 Spring 注解魔法和漫长启动时间，让 Java 开发者也能享受 Laravel 标志性的优雅开发体验。

---

## 为什么选择 Larava？

| 维度 | Laravel (PHP) | Laravel Rust | Laravel Go | **Larava (Java 21+)** |
| :--- | :--- | :--- | :--- | :--- |
| **底层并发模型** | PHP-FPM / Octane | Tokio + Axum | `net/http` + Goroutines | **JDK `HttpServer` + Java 21 Virtual Threads** |
| **路由分层** | `routes/web` & `routes/api` | `routes/web` & `routes/api` | `routes/web` & `routes/api` | **`router.web(...)` & `router.api(...)`** |
| **依赖装配** | Service Container | Traits / Crates | 显式 `services.go` | **显式轻量 `Container` + 构造注入（零反射扫描）** |
| **数据校验** | `required\|email\|max:255` | 编译期类型校验 | 结构化校验 | **`request.validate(Map.of("email", "required\|email"))`** |
| **数据库与迁移** | Eloquent + Migrations | Typed ORM + Migrations | DB Models + Migrations | **Fluent `QueryBuilder` + `Schema` + `Migrator` + `ModelRepository<Record>`** |
| **鉴权与安全** | Hash / Crypt / Sanctum / Gate | Built-in Auth | Built-in Auth | **PBKDF2 `Hash` + AES-256-GCM `Crypt` + 零依赖 HS256 JWT + `Gate` RBAC** |
| **异步队列与定时任务** | Queue + Scheduler | Queue + Scheduler | Queue + Scheduler | **Virtual Thread `Queue`（重试/死信）+ 5 字段 Cron `Scheduler`** |
| **模板与 SPA** | Blade + Inertia.js | View + Inertia.js | View + Inertia.js | **`BladeEngine` + 原生 `Inertia.js` 协议支持** |
| **CLI 工具** | `php artisan` | CLI | CLI | **`Artisan` CLI（`make:*`, `migrate`, `route:list`, `key:generate`）** |
| **AI 友好设计** | — | AI-First Guardrails | Built-in Agent Skills | **内置 [`AGENTS.md`](./AGENTS.md)，零隐式魔法，AI 编程助手开箱即懂** |

---

## 模块架构（12 个高内聚 Maven 模块）

```text
larava/
├── larava-core         # IoC Container, .env Env, Config, ServiceProvider, Virtual-Thread EventDispatcher, Json
├── larava-validation   # Laravel 风格规则校验 (required|email|min|max|between|in|regex|confirmed|自定义 Rule)
├── larava-cache        # CacheStore (MemoryCacheStore / FileCacheStore with TTL) + RateLimiter
├── larava-view         # BladeEngine (@extends/@section/@yield/@if/@foreach/{{ }}) + Inertia.js 协议
├── larava-http         # Java 21 Virtual Threads HTTP Server, Router, Middleware, Session, CORS, RateLimit, ExceptionHandler
├── larava-db           # JDBC Database, 事务, Fluent QueryBuilder, 分页 Page<T>, Schema/Blueprint, Migrator, ModelRepository
├── larava-auth         # PBKDF2 Hash, AES-256-GCM Crypt, 零依赖 HS256 JWT, AuthMiddleware, Gate RBAC
├── larava-queue        # VirtualThreadQueue (重试/退避/死信), SyncQueue, 5 字段 CronExpression & Scheduler
├── larava-mail         # MailMessage 构建器, LogMailer, ArrayMailer (测试断言)
├── larava-testing      # 零网络开销进程内 TestClient (actingAs, withBearerToken) + 链式 TestResponse 断言
├── larava-cli          # Artisan CLI (list, key:generate, route:list, migrate*, make:controller/model/migration/middleware/job)
└── larava-starter      # 完整可运行全栈示例（用户注册登录 + JWT + 异步欢迎邮件 + 文章 CRUD + Gate 权限 + Blade + Inertia）
```

---

## 30 秒快速上手

### 环境要求
- **JDK 21+**
- **Maven 3.9+**

### 构建并运行全部测试

```bash
mvn clean test
```

### 路由与校验示例

```java
Router router = new Router();
router.use(new CorsMiddleware());

// Web 路由（Blade 模板 / Inertia SPA）
router.web(List.of(new SessionMiddleware(sessionStore)), web -> {
    web.get("/", req -> Response.html(blade.render("home", Map.of("appName", "Larava"))));
    web.get("/dashboard", req -> Response.inertia(req, "Dashboard", Map.of("count", 42), "Dashboard"));
});

// API 路由（自动 422 校验错误、JWT 鉴权）
router.api(api -> {
    api.post("/posts", req -> {
        var data = req.validate(Map.of(
            "title", "required|string|min:3|max:160",
            "body",  "required|string|min:5"
        ));
        long id = posts.create(data);
        return Response.created(Map.of("id", id));
    });
});

// 启动 Java 21 虚拟线程 HTTP 服务器
new LaravaServer(router, 8080).start();
```

### 数据库迁移与 Fluent QueryBuilder

```java
schema.create("posts", table -> {
    table.id();
    table.bigInteger("user_id");
    table.string("title");
    table.text("body");
    table.bool("published").defaultValue(true);
    table.timestamps();
});

Page<Row> page = db.table("posts")
        .where("published", 1)
        .orderBy("id", "desc")
        .paginate(1, 10);
```

### Laravel 风格链式测试（零网络开销）

```java
TestClient.of(starter.router())
        .actingAs(alice)
        .postJson("/api/posts", Map.of("title", "Hello Larava", "body", "Java 21 FTW"))
        .assertCreated()
        .assertJsonPath("data.title", "Hello Larava");
```

### Artisan CLI 命令

```bash
# 先构建并安装本地模块
mvn clean install

# 查看全部命令
mvn -pl larava-starter exec:java -Dexec.args="list"

# 列出所有路由
mvn -pl larava-starter exec:java -Dexec.args="route:list"

# 生成 256-bit APP_KEY
mvn -pl larava-starter exec:java -Dexec.args="key:generate"

# 启动内置 Java 21 虚拟线程开发服务器（默认 8080 端口）
mvn -pl larava-starter exec:java -Dexec.args="serve"

# 脚手架生成控制器 / 模型 / 迁移 / 中间件 / 队列任务
# make:controller OrderController
# make:model Order
# make:migration CreateOrdersTable
# make:middleware AuditMiddleware
# make:job SendInvoiceJob
```

---

## 开源与贡献

欢迎提 Issue 与 Pull Request！请先阅读 [CONTRIBUTING.md](./CONTRIBUTING.md)。

本项目采用 [MIT License](./LICENSE) 开源协议。
