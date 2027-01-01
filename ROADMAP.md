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
| COILIX-00007 | versioned API documentation site with guides | in progress |
| COILIX-00009 | first release to Maven Central | in progress |

## 0.2 and later

Much of this is already in the code and will be part of the first release.

| Task | Feature | Status |
|---|---|---|
| COILIX-00005 | managed thread pools, `@Async` and `@Scheduled` | done |
| COILIX-00015 | prototype and lazy beans, `Provider[T]` | done |
| COILIX-00016 | application events | done |
| COILIX-00017 | startup benchmarks | planned |
| COILIX-00018 | `sbt new` project template | planned |
| COILIX-00020 | cats-effect integration: `IO` and `Resource` beans, `IORuntime` from Coilix pools, `CoilixIOApp` | done |
| COILIX-00040 | `security` core module: principal, roles and permissions as code, deny by default | done |
| COILIX-00023 | `web` module on http4s and Ember: HTTP contracts as annotated traits, typed errors, management port | in progress |
| COILIX-00041 | `cache` core module on Caffeine, then `@Cacheable` | done |
| COILIX-00042 | `keycloak` module: token validation with JWKS for several realms | done |
| COILIX-00024 | JSON on circe: `EncoderObject`, `DecoderObject` and `JsonObject` handles, declarative type shape, the HTTP bridge | done |
| COILIX-00025 | GraphQL types on Sangria: `derives InputObject` and `derives OutputObject` handles | done |
| COILIX-00047 | HTTP client | planned |
| COILIX-00049 | `entity` core module and `elasticsearch`: typed identifiers, repositories with revisions, mappings from types, sequences | done |
| COILIX-00054 | GraphQL queries and mutations from annotated methods (not yet specified) | planned |
| COILIX-00026 | `processing` module: background processors with shards, supervision and failure handling; more connectors follow | in progress |
| COILIX-00027 | `cluster` core module: identity of a replica and calls between replicas; a network transport follows | in progress |
| COILIX-00030 | `diagnostics` core module: fatal errors, health and thread checks; virtual threads and memory follow | in progress |
| COILIX-00032 | `kafka` and `processing-kafka` modules on fs2-kafka | done |
| COILIX-00033 | `logging` module with levels from the configuration, and `logF` for code in `IO` | done |
| COILIX-00034 | `i18n` core module: message catalogs and translated errors | done |
| COILIX-00044 | `metrics` core module and `opentelemetry` module | done |
| COILIX-00050 | registries of annotated objects (`@Registered`) | done |

## Known limitations

- Wiring errors are reported at startup, not at compile time ([ADR 0002](docs/adr/0002-runtime-reflection-and-java-annotations.md)).
- Only constructor injection is supported, and dependency cycles are startup errors ([ADR 0004](docs/adr/0004-immutable-context-and-constructor-injection.md)).

## 1.0

Version 1.0 freezes the public API under [Semantic Versioning](docs/architecture/versioning.md). It requires the features above, at least one feature module (such as `web` or `elasticsearch`), and feedback from real applications on the `0.x` releases.
