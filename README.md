# Coilix

[![CI](https://github.com/Coilix/coilix/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/Coilix/coilix/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Scala](https://img.shields.io/badge/scala-3.9%2B-red.svg)](https://www.scala-lang.org/)
[![JDK](https://img.shields.io/badge/jdk-17%2B-orange.svg)](https://adoptium.net/)

Coilix is a dependency injection and application framework for Scala 3. Its API is modeled on the Spring Framework, so annotations such as `@Component`, `@Service` and `@Value` work the way Spring developers expect, while the implementation is written from scratch in idiomatic Scala: immutable registries, traits with replaceable default implementations and a compiler plugin for logging.

> Coilix is in early development (`0.x`). The API can change between minor versions.

## Example

```scala
import dev.coilix.annotation.{CoilixApplication, Component, Service, Slf4s}
import dev.coilix.boot.{ApplicationArguments, ApplicationRunner, CoilixIOApp}

trait UserService {
  def listUsers(): List[String]
}

@Service
final class FixedUserService extends UserService {
  override def listUsers(): List[String] = List("Alice", "Bob")
}

@Component
@Slf4s
final class Greeter(users: UserService) extends ApplicationRunner {
  override def run(arguments: ApplicationArguments): Unit =
    users.listUsers().foreach(user => log.info(s"Hello, $user"))
}

@CoilixApplication
object App extends CoilixIOApp
```

`CoilixIOApp` starts the application as an `IOApp` of cats-effect: it scans the package of the application object, creates the beans, injects them through constructors, loads `application.yaml` (or `.conf`, `.properties`) from the classpath, calls every `ApplicationRunner` and runs until `SIGTERM` or Ctrl+C closes the context.

## Features

- constructor injection with `@Component`, `@Service`, `@Repository`, `@Qualifier`, `@Primary` and `@Order`, including `Option[T]` and `List[T]` dependencies,
- `@Configuration` classes with `@Bean` methods,
- configuration from HOCON, YAML and properties files, command-line options and system properties, bound with `@Value` and `@ConfigurationProperties` to scalars, collections, options and case classes,
- every framework component can be replaced in configuration with a `class` key under its `coilix.*` path,
- work in cats-effect `IO`: beans made by `IO` and `Resource`, `@Scheduled` and `@Async` methods, application events and lifecycle methods,
- health checks, graceful shutdown in phases and a reaction to fatal errors,
- profiles, conditional beans, value types, and contexts for munit tests,
- `@Slf4s` compiler plugin that adds an SLF4J `log` field and `logF`, the same logger in `IO`, with an [IntelliJ IDEA plugin](https://github.com/Coilix/coilix-intellij) that makes the fields visible in the editor.

## Modules

| Artifact | Contents |
|---|---|
| `coilix-common` | shared types, validation, messages, registries and the protobuf codec |
| `coilix-annotations` | runtime annotations (Java) |
| `coilix-compiler-plugin` | compiler plugin for `@Slf4s` and `@Registered` |
| `coilix-config` | configuration loading and component overrides |
| `coilix-context` | the IoC container |
| `coilix-concurrency` | the cats-effect runtime, executors, `@Scheduled` and `@Async` |
| `coilix-cluster` | identity of a replica and calls between replicas |
| `coilix-events` | application events in memory |
| `coilix-diagnostics` | health and thread checks |
| `coilix-cache` | caches on Caffeine, `@Cacheable` |
| `coilix-security` | roles, permissions and access rules |
| `coilix-i18n` | translated messages |
| `coilix-metrics` | metrics on the OpenTelemetry API |
| `coilix-entity` | entities, queries and repositories, independent of the store |
| `coilix-boot` | application startup |
| `coilix-testkit` | Coilix contexts in munit tests (test dependency) |

Optional modules are versioned separately from the core:

| Artifact | Contents |
|---|---|
| `coilix-web`, `coilix-web-circe` | HTTP endpoints on http4s, with JSON bodies |
| `coilix-json`, `coilix-graphql` | JSON on circe and GraphQL types on Sangria |
| `coilix-processing` | background processors split into shards |
| `coilix-kafka`, `coilix-processing-kafka` | Kafka clients and processors that read topics |
| `coilix-keycloak`, `coilix-keycloak-admin` | Keycloak tokens and its Admin API |
| `coilix-opentelemetry` | metrics for Prometheus and over OTLP |
| `coilix-logging` | logging backend with levels from the configuration |
| `coilix-elasticsearch`, `coilix-elasticsearch-testkit` | entities in Elasticsearch and their tests |

## Installation

Coilix has not been released yet. The first release will be published to Maven Central under the `dev.coilix` group:

```scala
libraryDependencies += "dev.coilix" %% "coilix-boot" % "<version>"
```

Requirements: Scala 3.9 or newer and JDK 17 or newer.

## Building

```sh
sbt testFull      # all tests
sbt testCoverage  # tests with a coverage report
sbt demo/run      # the demo application, which serves HTTP until Ctrl+C
sbt "demo/run --coilix.cats-effect.exit-after-runners=true"   # the demo, ending after its runners
sbt doc           # API documentation
```

While the demo runs, its endpoints answer on port 8080 and its health on port 8081:

```sh
curl localhost:8080/service-board/hours
curl -H 'Authorization: Bearer badge-ann' localhost:8080/service-board/jobs
curl -X POST -H 'Authorization: Bearer badge-bob' 'localhost:8080/service-board/jobs/TMBJJ7NE8J0000002%20oil/close'
curl localhost:8081/health/readiness
```

## Roadmap

Planned features and their order are in [ROADMAP.md](ROADMAP.md).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Security issues: see [SECURITY.md](SECURITY.md). This project follows the [Contributor Covenant](CODE_OF_CONDUCT.md).

## License

Coilix is licensed under the [Apache License, Version 2.0](LICENSE).

## Trademarks

Coilix is an independent project. It is not affiliated with, sponsored by or endorsed by Broadcom Inc. or the Spring team. Spring is a trademark of Broadcom Inc. and/or its subsidiaries.
