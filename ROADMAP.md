# Roadmap

Coilix is in early development. This page lists what is planned and in which order. Each item links to a task in [tasks/](tasks/README.md), where the scope and acceptance criteria are described (in Polish). The order can change; the task index has the current status.

## 0.1: first release

The goal of the first release is a usable dependency injection container with configuration, startup and testing support, published to Maven Central.

| Task | Feature | Status |
|---|---|---|
| COILIX-00002 | application startup with `@CoilixApplication` and `ApplicationRunner` | done |
| COILIX-00003 | configuration files, `@Value`, `@ConfigurationProperties`, `@Configuration` and `@Bean` | done |
| COILIX-00012 | correct creation order for `Option[T]` and `List[T]` dependencies | done |
| COILIX-00004 | lifecycle callbacks: `@PostConstruct` and `@PreDestroy` | done |
| COILIX-00010 | optional modules discovered from the classpath | done |
| COILIX-00022 | value types (`@ValueType`, `Secret`), enums (`@Enumerated`), validation and `EditOption` | done |
| COILIX-00014 | profiles and conditional beans | done |
| COILIX-00013 | test support module (`coilix-testkit`) | done |
| COILIX-00007 | versioned API documentation site | planned |
| COILIX-00009 | first release to Maven Central | in progress |

## 0.2 and later

| Task | Feature |
|---|---|
| COILIX-00005 | managed thread pools, `@Async` and `@Scheduled` |
| COILIX-00015 | prototype and lazy beans, `Provider[T]` |
| COILIX-00016 | application events |
| COILIX-00017 | startup benchmarks |
| COILIX-00018 | `sbt new` project template |
| COILIX-00020 | cats-effect integration: `IO` and `Resource` beans, `IORuntime` from Coilix pools, `CoilixIOApp` |
| COILIX-00040 | `security` core module: principal, roles and permissions as code, deny by default |
| COILIX-00023 | `web` module on http4s and Ember: HTTP contracts as annotated traits, typed errors, management port |
| COILIX-00041 | `cache` core module on Caffeine, then `@Cacheable` |
| COILIX-00042 | `keycloak` module: token validation with JWKS for several realms |
| COILIX-00024 | JSON on circe: `EncoderObject`, `DecoderObject` and `JsonObject` handles, declarative type shape, the HTTP bridge |
| COILIX-00025 | GraphQL on Sangria: trait contracts and CQRS operations, per-user schema variants, batch loading |
| COILIX-00045 | GraphQL subscriptions as CQRS operations |
| COILIX-00046 | GraphQL in the demo application |
| COILIX-00047 | HTTP client and GraphQL client |
| COILIX-00048 | GraphQL query batching and persisted queries |
| COILIX-00049 | data layer: entities, repositories, Elasticsearch, dynamic GraphQL queries (not yet specified) |

## Known limitations

- Wiring errors are reported at startup, not at compile time ([ADR 0002](docs/adr/0002-runtime-reflection-and-java-annotations.md)).
- Only constructor injection is supported, and dependency cycles are startup errors ([ADR 0004](docs/adr/0004-immutable-context-and-constructor-injection.md)).

## 1.0

Version 1.0 freezes the public API under [Semantic Versioning](docs/architecture/versioning.md). It requires the features above, at least one feature module (`web` or `data`), and feedback from real applications on the `0.x` releases.
