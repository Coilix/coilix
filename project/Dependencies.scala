import sbt.*

object Dependencies {
  val typesafeConfig:    ModuleID = "com.typesafe"    % "config"              % "1.4.9"
  val snakeyamlEngine:   ModuleID = "org.snakeyaml"   % "snakeyaml-engine"    % "3.2"
  val reflections:       ModuleID = "org.reflections" % "reflections"         % "0.10.2"
  val slf4jApi:          ModuleID = "org.slf4j"       % "slf4j-api"           % "2.0.20"
  val slf4jSimple:       ModuleID = "org.slf4j"       % "slf4j-simple"        % "2.0.20"
  val munit:             ModuleID = "org.scalameta"  %% "munit"               % "1.3.6"
  val catsEffect:        ModuleID = "org.typelevel"  %% "cats-effect"         % "3.7.1"
  val munitCatsEffect:   ModuleID = "org.typelevel"  %% "munit-cats-effect"   % "2.2.1"
  val catsEffectTestkit: ModuleID = "org.typelevel"  %% "cats-effect-testkit" % "3.7.1"
  val fs2Core:           ModuleID = "co.fs2"         %% "fs2-core"            % "3.16.0"

  /** The http4s server Ember and its DSL, for the web module. */
  val http4s: Seq[ModuleID] = Seq(
    "org.http4s" %% "http4s-ember-server" % "0.23.39",
    "org.http4s" %% "http4s-dsl"          % "0.23.39"
  )

  /** The API of OpenTelemetry, which records metrics without an SDK, for the metrics module. */
  val openTelemetryApi: ModuleID = "io.opentelemetry" % "opentelemetry-api" % "1.68.0"

  /**
   * The SDK of OpenTelemetry with its OTLP exporter over the HTTP client of the JDK instead of OkHttp, for the opentelemetry
   * module.
   */
  val openTelemetrySdk: Seq[ModuleID] = Seq(
    "io.opentelemetry"  % "opentelemetry-sdk"                 % "1.68.0",
    ("io.opentelemetry" % "opentelemetry-exporter-otlp"       % "1.68.0").exclude(
      "io.opentelemetry",
      "opentelemetry-exporter-sender-okhttp"
    ),
    "io.opentelemetry"  % "opentelemetry-exporter-sender-jdk" % "1.68.0"
  )

  /** The SDK of OpenTelemetry with a reader in memory, for the tests of the metrics module. */
  val openTelemetrySdkTesting: Seq[ModuleID] = Seq(
    "io.opentelemetry" % "opentelemetry-sdk-metrics" % "1.68.0",
    "io.opentelemetry" % "opentelemetry-sdk-testing" % "1.68.0"
  )

  /** The in-memory cache Caffeine, for the cache module. */
  val caffeine: ModuleID = "com.github.ben-manes.caffeine" % "caffeine" % "3.3.1"

  /** The JSON library circe, for the json module. */
  val circeCore: ModuleID = "io.circe" %% "circe-core" % "0.14.17"

  /** The Jawn parser of circe, which reads JSON from bytes, for the web-circe module. */
  val circeJawn: ModuleID = "io.circe" %% "circe-jawn" % "0.14.17"

  /** The GraphQL library Sangria with its derivation macros, for the graphql module. */
  val sangria: ModuleID = "org.sangria-graphql" %% "sangria" % "4.2.19"

  /** The bridge between Sangria and circe, which reads GraphQL input through the JSON decoders, for the graphql module. */
  val sangriaCirce: ModuleID = "org.sangria-graphql" %% "sangria-circe" % "1.3.2"

  /** JOSE and JWT with the JSON Web Key sets, for checking the access tokens in the keycloak module. */
  val nimbusJoseJwt: ModuleID = "com.nimbusds" % "nimbus-jose-jwt" % "10.11"

  /** The http4s client Ember, for fetching the keys of the realms in the keycloak module. */
  val http4sEmberClient: ModuleID = "org.http4s" %% "http4s-ember-client" % "0.23.39"

  /** Keycloak in a Testcontainers container, for the integration tests of the keycloak module. */
  val keycloakContainer: Seq[ModuleID] = Seq("com.github.dasniko" % "testcontainers-keycloak" % "4.4.1")

  /** An SMTP server in the test JVM, for the e-mails Keycloak sends in the integration tests of the keycloak-admin module. */
  val greenMail: ModuleID = "com.icegreen" % "greenmail" % "2.1.16"

  /** The Elasticsearch client elastic4s on the http4s client Ember, with circe for documents, for the elasticsearch module. */
  val elastic4s: Seq[ModuleID] = Seq(
    "nl.gn0s1s"  %% "elastic4s-client-http4s" % "9.5.2",
    "nl.gn0s1s"  %% "elastic4s-json-circe"    % "9.5.2",
    "org.http4s" %% "http4s-ember-client"     % "0.23.39"
  )

  /** Elasticsearch in a Testcontainers container, for the integration tests of the elasticsearch module. */
  val elasticsearchContainer: ModuleID = "org.testcontainers" % "testcontainers-elasticsearch" % "2.0.5"

  /** The image of Elasticsearch for the integration tests, always the latest release. */
  val elasticsearchImage: String = "docker.elastic.co/elasticsearch/elasticsearch:9.6.0"

  /** The Kafka client on fs2 and cats-effect, for the kafka module. */
  val fs2Kafka: ModuleID = "com.github.fd4s" %% "fs2-kafka" % "3.9.1"

  /** A Kafka broker inside the JVM of a test, in the Kafka version of fs2-kafka. */
  val embeddedKafka: ModuleID = "io.github.embeddedkafka" %% "embedded-kafka" % "3.9.1"

  /**
   * Bridges that send java.util.logging, the Log4j 2 API and Commons Logging to SLF4J, so libraries that use them log through
   * the logging module.
   */
  val loggingBridges: Seq[ModuleID] = Seq(
    "org.slf4j"                % "jul-to-slf4j"   % "2.0.20",
    "org.slf4j"                % "jcl-over-slf4j" % "2.0.20",
    "org.apache.logging.log4j" % "log4j-to-slf4j" % "2.26.1"
  )

  /** Log4j 2 behind SLF4J, with a working MDC, for the demo and the tests of MDC propagation. */
  val log4jSlf4j: Seq[ModuleID] = Seq(
    "org.apache.logging.log4j" % "log4j-slf4j2-impl" % "2.26.1",
    "org.apache.logging.log4j" % "log4j-core"        % "2.26.1"
  )

  /**
   * The wartremover library for the custom warts in tools/warts, in the version of the sbt-wartremover plugin from
   * project/plugins.sbt and for the exact Scala version, because the warts run inside the compiler.
   */
  val wartremover: ModuleID = ("org.wartremover" % "wartremover" % "3.6.3").cross(CrossVersion.full)

  def scalaCompiler(scalaVersion: String): ModuleID =
    "org.scala-lang" %% "scala3-compiler" % scalaVersion
}
